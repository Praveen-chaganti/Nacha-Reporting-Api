package com.payments.nacha.service;

import com.payments.nacha.dto.*;
import com.payments.nacha.entity.*;
import com.payments.nacha.exception.FileProcessingException;
import com.payments.nacha.exception.ResourceNotFoundException;
import com.payments.nacha.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class NachaProcessingService {
    
    private final NachaFileRepository nachaFileRepository;
    private final BatchRepository batchRepository;
    private final TransactionRepository transactionRepository;
    private final ReportRepository reportRepository;
    
    private final FileStorageService fileStorageService;
    private final NachaParserService nachaParserService;
    private final ReportGenerationService reportGenerationService;
    
    /**
     * Process uploaded NACHA file
     */
    @Transactional
    public FileUploadResponse processFile(MultipartFile file, FileUploadRequest request) {
        log.info("Processing NACHA file: {}", file.getOriginalFilename());
        
        // Store the uploaded file
        FileStorageService.StoredFileInfo storedFile = fileStorageService.storeUploadedFile(file);
        
        // Check for duplicate file
        if (nachaFileRepository.findByFileHash(storedFile.getFileHash()).isPresent()) {
            throw new FileProcessingException("This file has already been processed");
        }
        
        // Create file entity
        NachaFileEntity nachaFileEntity = NachaFileEntity.builder()
                .fileName(storedFile.getOriginalFilename())
                .fileHash(storedFile.getFileHash())
                .fileSize(storedFile.getFileSize())
                .storagePath(storedFile.getStoragePath())
                .uploadedAt(LocalDateTime.now())
                .processedAt(LocalDateTime.now())
                .status(NachaFileEntity.ProcessingStatus.PROCESSING)
                .build();
        
        nachaFileEntity = nachaFileRepository.save(nachaFileEntity);
        
        try {
            // Parse the NACHA file
            InputStream fileStream = fileStorageService.getUploadedFileStream(storedFile.getStoragePath());
            NachaParserService.ParsedNachaData parsedData = nachaParserService.parse(fileStream, storedFile.getOriginalFilename());
            
            // Update file entity with parsed data
            updateFileEntityFromParsedData(nachaFileEntity, parsedData);
            
            // Save batches and transactions
            for (BatchEntity batch : parsedData.getBatches()) {
                nachaFileEntity.addBatch(batch);
            }
            
            nachaFileEntity.setProcessedAt(LocalDateTime.now());
            nachaFileEntity.setStatus(NachaFileEntity.ProcessingStatus.COMPLETED);
            nachaFileEntity = nachaFileRepository.save(nachaFileEntity);
            
            log.info("Successfully processed file ID: {}", nachaFileEntity.getId());
            
            // Generate reports if requested
            List<ReportEntity> reports = new ArrayList<>();
            if (request.getGenerateReportsImmediately()) {
                reports = reportGenerationService.generateReports(
                        nachaFileEntity.getId(),
                        request.getReportType(),
                        request.getReportFormat(),
                        request.getGrouping()
                );
            }
            
            return buildFileUploadResponse(nachaFileEntity, reports);
            
        } catch (Exception e) {
            nachaFileEntity.setStatus(NachaFileEntity.ProcessingStatus.FAILED);
            nachaFileEntity.setErrorMessage(e.getMessage());
            nachaFileRepository.save(nachaFileEntity);
            
            log.error("Failed to process file: {}", storedFile.getOriginalFilename(), e);
            throw new FileProcessingException("Failed to process file: " + e.getMessage(), e);
        }
    }
    
    /**
     * Get file details by ID
     */
    @Transactional(readOnly = true)
    public FileDetailsResponse getFileDetails(Long fileId) {
        NachaFileEntity file = nachaFileRepository.findById(fileId)
                .orElseThrow(() -> new ResourceNotFoundException("NACHA File", "id", fileId));
        
        List<BatchEntity> batches = batchRepository.findByNachaFileIdOrderByBatchNumber(fileId);
        List<ReportEntity> reports = reportRepository.findByNachaFileId(fileId);
        
        return buildFileDetailsResponse(file, batches, reports);
    }
    
    /**
     * Get all processed files
     */
    @Transactional(readOnly = true)
    public List<FileUploadResponse> getAllFiles() {
        List<NachaFileEntity> files = nachaFileRepository.findAllOrderByUploadedAtDesc();
        
        return files.stream()
                .map(file -> {
                    List<ReportEntity> reports = reportRepository.findByNachaFileId(file.getId());
                    return buildFileUploadResponse(file, reports);
                })
                .collect(Collectors.toList());
    }
    
    /**
     * Get transaction summaries for a file
     */
    @Transactional(readOnly = true)
    public List<TransactionSummaryDTO> getTransactionSummaries(Long fileId, String groupBy) {
        NachaFileEntity file = nachaFileRepository.findById(fileId)
                .orElseThrow(() -> new ResourceNotFoundException("NACHA File", "id", fileId));
        
        if ("ODFI".equalsIgnoreCase(groupBy)) {
            return generateOdfiSummaries(fileId);
        } else if ("RDFI".equalsIgnoreCase(groupBy)) {
            return generateRdfiSummaries(fileId);
        } else {
            throw new IllegalArgumentException("Invalid groupBy parameter. Must be 'ODFI' or 'RDFI'");
        }
    }
    
    /**
     * Delete a processed file and all associated data
     */
    @Transactional
    public void deleteFile(Long fileId) {
        NachaFileEntity file = nachaFileRepository.findById(fileId)
                .orElseThrow(() -> new ResourceNotFoundException("NACHA File", "id", fileId));
        
        // Delete physical files
        fileStorageService.deleteFile(file.getStoragePath());
        
        for (ReportEntity report : file.getReports()) {
            fileStorageService.deleteFile(report.getStoragePath());
        }
        
        // Delete from database (cascade will handle related entities)
        nachaFileRepository.delete(file);
        
        log.info("Deleted file ID: {} and all associated data", fileId);
    }
    
    // Helper methods
    
    private void updateFileEntityFromParsedData(NachaFileEntity entity, NachaParserService.ParsedNachaData data) {
        entity.setImmediateDestination(data.getImmediateDestination());
        entity.setImmediateOrigin(data.getImmediateOrigin());
        entity.setImmediateDestinationName(data.getImmediateDestinationName());
        entity.setImmediateOriginName(data.getImmediateOriginName());
        entity.setBatchCount(data.getBatchCount());
        entity.setTotalEntryCount(data.getTotalEntryCount());
        entity.setTotalReturnCount(data.getTotalReturnCount());
        entity.setTotalCreditAmount(data.getTotalCreditAmount());
        entity.setTotalDebitAmount(data.getTotalDebitAmount());
        entity.setNetAmount(data.getNetAmount());
    }
    
    private FileUploadResponse buildFileUploadResponse(NachaFileEntity file, List<ReportEntity> reports) {
        List<FileUploadResponse.ReportInfo> reportInfos = reports.stream()
                .map(report -> FileUploadResponse.ReportInfo.builder()
                        .reportId(report.getId())
                        .reportName(report.getReportName())
                        .reportType(report.getReportType().name())
                        .format(report.getFormat().name())
                        .downloadUrl("/api/reports/" + report.getId() + "/download")
                        .fileSize(report.getFileSize())
                        .generatedAt(report.getGeneratedAt())
                        .build())
                .collect(Collectors.toList());
        
        return FileUploadResponse.builder()
                .fileId(file.getId())
                .fileName(file.getFileName())
                .fileSize(file.getFileSize())
                .fileHash(file.getFileHash())
                .status(file.getStatus())
                .uploadedAt(file.getUploadedAt())
                .processedAt(file.getProcessedAt())
                .message("File processed successfully")
                .batchCount(file.getBatchCount())
                .totalEntryCount(file.getTotalEntryCount())
                .totalReturnCount(file.getTotalReturnCount())
                .totalCreditAmount(file.getTotalCreditAmount())
                .totalDebitAmount(file.getTotalDebitAmount())
                .netAmount(file.getNetAmount())
                .reports(reportInfos)
                .build();
    }
    
    private FileDetailsResponse buildFileDetailsResponse(NachaFileEntity file, 
                                                         List<BatchEntity> batches,
                                                         List<ReportEntity> reports) {
        List<FileDetailsResponse.BatchSummary> batchSummaries = batches.stream()
                .map(batch -> FileDetailsResponse.BatchSummary.builder()
                        .id(batch.getId())
                        .batchNumber(batch.getBatchNumber())
                        .companyName(batch.getCompanyName())
                        .secCode(batch.getSecCode())
                        .odfiRoutingNumber(batch.getOdfiRoutingNumber())
                        .entryCount(batch.getEntryCount())
                        .returnCount(batch.getReturnCount())
                        .totalCreditAmount(batch.getTotalCreditAmount())
                        .totalDebitAmount(batch.getTotalDebitAmount())
                        .netAmount(batch.getNetAmount())
                        .build())
                .collect(Collectors.toList());
        
        List<FileUploadResponse.ReportInfo> reportInfos = reports.stream()
                .map(report -> FileUploadResponse.ReportInfo.builder()
                        .reportId(report.getId())
                        .reportName(report.getReportName())
                        .reportType(report.getReportType().name())
                        .format(report.getFormat().name())
                        .downloadUrl("/api/reports/" + report.getId() + "/download")
                        .fileSize(report.getFileSize())
                        .generatedAt(report.getGeneratedAt())
                        .build())
                .collect(Collectors.toList());
        
        return FileDetailsResponse.builder()
                .id(file.getId())
                .fileName(file.getFileName())
                .fileSize(file.getFileSize())
                .status(file.getStatus())
                .uploadedAt(file.getUploadedAt())
                .processedAt(file.getProcessedAt())
                .immediateDestination(file.getImmediateDestination())
                .immediateOrigin(file.getImmediateOrigin())
                .immediateDestinationName(file.getImmediateDestinationName())
                .immediateOriginName(file.getImmediateOriginName())
                .batchCount(file.getBatchCount())
                .totalEntryCount(file.getTotalEntryCount())
                .totalReturnCount(file.getTotalReturnCount())
                .totalCreditAmount(file.getTotalCreditAmount())
                .totalDebitAmount(file.getTotalDebitAmount())
                .netAmount(file.getNetAmount())
                .batches(batchSummaries)
                .reports(reportInfos)
                .build();
    }
    
    private List<TransactionSummaryDTO> generateOdfiSummaries(Long fileId) {
        List<BatchEntity> batches = batchRepository.findByNachaFileId(fileId);
        
        return batches.stream()
                .collect(Collectors.groupingBy(BatchEntity::getOdfiRoutingNumber))
                .entrySet().stream()
                .map(entry -> {
                    String routing = entry.getKey();
                    List<BatchEntity> routingBatches = entry.getValue();
                    
                    return TransactionSummaryDTO.builder()
                            .routingNumber(routing)
                            .bankName(routingBatches.get(0).getCompanyName())
                            .totalTransactions(routingBatches.stream()
                                    .mapToInt(BatchEntity::getEntryCount).sum())
                            .creditCount((int) routingBatches.stream()
                                    .flatMap(b -> b.getTransactions().stream())
                                    .filter(TransactionEntity::getIsCredit).count())
                            .debitCount((int) routingBatches.stream()
                                    .flatMap(b -> b.getTransactions().stream())
                                    .filter(TransactionEntity::getIsDebit).count())
                            .returnCount(routingBatches.stream()
                                    .mapToInt(BatchEntity::getReturnCount).sum())
                            .totalCreditAmount(routingBatches.stream()
                                    .map(BatchEntity::getTotalCreditAmount)
                                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add))
                            .totalDebitAmount(routingBatches.stream()
                                    .map(BatchEntity::getTotalDebitAmount)
                                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add))
                            .netAmount(routingBatches.stream()
                                    .map(BatchEntity::getNetAmount)
                                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add))
                            .build();
                })
                .collect(Collectors.toList());
    }
    
    private List<TransactionSummaryDTO> generateRdfiSummaries(Long fileId) {
        List<TransactionEntity> transactions = transactionRepository.findByNachaFileId(fileId);
        
        return transactions.stream()
                .collect(Collectors.groupingBy(TransactionEntity::getRdfiRoutingNumber))
                .entrySet().stream()
                .map(entry -> {
                    String routing = entry.getKey();
                    List<TransactionEntity> routingTransactions = entry.getValue();
                    
                    return TransactionSummaryDTO.builder()
                            .routingNumber(routing)
                            .bankName(routingTransactions.get(0).getIndividualName())
                            .totalTransactions(routingTransactions.size())
                            .creditCount((int) routingTransactions.stream()
                                    .filter(TransactionEntity::getIsCredit).count())
                            .debitCount((int) routingTransactions.stream()
                                    .filter(TransactionEntity::getIsDebit).count())
                            .returnCount((int) routingTransactions.stream()
                                    .filter(TransactionEntity::getIsReturn).count())
                            .totalCreditAmount(routingTransactions.stream()
                                    .filter(TransactionEntity::getIsCredit)
                                    .map(TransactionEntity::getAmount)
                                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add))
                            .totalDebitAmount(routingTransactions.stream()
                                    .filter(TransactionEntity::getIsDebit)
                                    .map(TransactionEntity::getAmount)
                                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add))
                            .netAmount(routingTransactions.stream()
                                    .map(t -> t.getIsCredit() ? t.getAmount() : t.getAmount().negate())
                                    .reduce(java.math.BigDecimal.ZERO, java.math.BigDecimal::add))
                            .build();
                })
                .collect(Collectors.toList());
    }
}
