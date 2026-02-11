package com.payments.nacha.service;

import com.payments.nacha.dto.TransactionSummaryDTO;
import com.payments.nacha.entity.*;
import com.payments.nacha.exception.ResourceNotFoundException;
import com.payments.nacha.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ReportGenerationService {
    
    private final NachaFileRepository nachaFileRepository;
    private final BatchRepository batchRepository;
    private final TransactionRepository transactionRepository;
    private final ReportRepository reportRepository;
    private final FileStorageService fileStorageService;
    
    private static final DateTimeFormatter FILENAME_FORMATTER = 
            DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
    
    /**
     * Generate reports for a processed NACHA file
     */
    @Transactional
    public List<ReportEntity> generateReports(Long fileId, 
                                              ReportEntity.ReportType reportType,
                                              ReportEntity.ReportFormat format,
                                              ReportEntity.GroupingType grouping) {
        NachaFileEntity file = nachaFileRepository.findById(fileId)
                .orElseThrow(() -> new ResourceNotFoundException("NACHA File", "id", fileId));
        
        List<ReportEntity> reports = new ArrayList<>();
        
        try {
            if (format == ReportEntity.ReportFormat.EXCEL) {
                byte[] excelContent = generateExcelReport(file, reportType, grouping);
                String timestamp = LocalDateTime.now().format(FILENAME_FORMATTER);
                String reportName = String.format("%s_%s_%s.xlsx", 
                        file.getFileName().replace(".txt", ""), 
                        reportType.name().toLowerCase(),
                        timestamp);
                
                String storagePath = fileStorageService.storeReport(reportName, excelContent);
                
                ReportEntity report = ReportEntity.builder()
                        .nachaFile(file)
                        .reportName(reportName)
                        .reportType(reportType)
                        .format(format)
                        .grouping(grouping)
                        .storagePath(storagePath)
                        .fileSize((long) excelContent.length)
                        .generatedAt(LocalDateTime.now())
                        .build();
                
                reports.add(reportRepository.save(report));
                
            } else if (format == ReportEntity.ReportFormat.CSV) {
                // Generate CSV reports based on grouping
                List<byte[]> csvContents = generateCsvReports(file, reportType, grouping);
                String timestamp = LocalDateTime.now().format(FILENAME_FORMATTER);
                
                int index = 0;
                for (byte[] csvContent : csvContents) {
                    String suffix = index > 0 ? "_" + index : "";
                    String reportName = String.format("%s_%s_%s%s.csv", 
                            file.getFileName().replace(".txt", ""), 
                            reportType.name().toLowerCase(),
                            timestamp,
                            suffix);
                    
                    String storagePath = fileStorageService.storeReport(reportName, csvContent);
                    
                    ReportEntity report = ReportEntity.builder()
                            .nachaFile(file)
                            .reportName(reportName)
                            .reportType(reportType)
                            .format(format)
                            .grouping(grouping)
                            .storagePath(storagePath)
                            .fileSize((long) csvContent.length)
                            .generatedAt(LocalDateTime.now())
                            .build();
                    
                    reports.add(reportRepository.save(report));
                    index++;
                }
            }
            
            log.info("Generated {} reports for file ID: {}", reports.size(), fileId);
            
        } catch (IOException e) {
            log.error("Failed to generate reports for file ID: {}", fileId, e);
            throw new RuntimeException("Failed to generate reports", e);
        }
        
        return reports;
    }
    
    /**
     * Generate Excel report with multiple sheets
     */
    private byte[] generateExcelReport(NachaFileEntity file, 
                                       ReportEntity.ReportType reportType,
                                       ReportEntity.GroupingType grouping) throws IOException {
        try (Workbook workbook = new XSSFWorkbook(); 
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle currencyStyle = createCurrencyStyle(workbook);
            CellStyle totalStyle = createTotalStyle(workbook);
            
            // Overview sheet
            createOverviewSheet(workbook, file, headerStyle, currencyStyle, totalStyle);
            
            // Summary sheets based on grouping
            if (grouping == ReportEntity.GroupingType.ODFI || grouping == ReportEntity.GroupingType.BOTH) {
                createOdfiSummarySheet(workbook, file, headerStyle, currencyStyle, totalStyle);
            }
            
            if (grouping == ReportEntity.GroupingType.RDFI || grouping == ReportEntity.GroupingType.BOTH) {
                createRdfiSummarySheet(workbook, file, headerStyle, currencyStyle, totalStyle);
            }
            
            // Returns sheet if applicable
            if (file.getTotalReturnCount() > 0) {
                createReturnsSheet(workbook, file, headerStyle, currencyStyle);
            }
            
            workbook.write(outputStream);
            return outputStream.toByteArray();
        }
    }
    
    private void createOverviewSheet(Workbook workbook, NachaFileEntity file,
                                    CellStyle headerStyle, CellStyle currencyStyle,
                                    CellStyle totalStyle) {
        Sheet sheet = workbook.createSheet("Overview");
        int rowNum = 0;
        
        // Title
        Row titleRow = sheet.createRow(rowNum++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("NACHA File Processing Summary");
        titleCell.setCellStyle(headerStyle);
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 3));
        rowNum++;
        
        // File information
        createLabelValueRow(sheet, rowNum++, "File Name:", file.getFileName());
        createLabelValueRow(sheet, rowNum++, "Processed:", 
                file.getProcessedAt().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        createLabelValueRow(sheet, rowNum++, "Status:", file.getStatus().name());
        rowNum++;
        
        // Statistics
        createLabelValueRow(sheet, rowNum++, "Total Batches:", String.valueOf(file.getBatchCount()));
        createLabelValueRow(sheet, rowNum++, "Total Transactions:", String.valueOf(file.getTotalEntryCount()));
        createLabelValueRow(sheet, rowNum++, "Total Returns:", String.valueOf(file.getTotalReturnCount()));
        rowNum++;
        
        // Financial summary
        Row headerRow = sheet.createRow(rowNum++);
        headerRow.createCell(0).setCellValue("Financial Summary");
        headerRow.getCell(0).setCellStyle(headerStyle);
        
        createCurrencyRow(sheet, rowNum++, "Total Credits:", file.getTotalCreditAmount(), currencyStyle);
        createCurrencyRow(sheet, rowNum++, "Total Debits:", file.getTotalDebitAmount(), currencyStyle);
        createCurrencyRow(sheet, rowNum++, "Net Amount:", file.getNetAmount(), totalStyle);
        
        // Auto-size columns
        sheet.autoSizeColumn(0);
        sheet.autoSizeColumn(1);
    }
    
    private void createOdfiSummarySheet(Workbook workbook, NachaFileEntity file,
                                       CellStyle headerStyle, CellStyle currencyStyle,
                                       CellStyle totalStyle) {
        Sheet sheet = workbook.createSheet("ODFI Summary");
        
        // Get ODFI summaries
        List<TransactionSummaryDTO> summaries = generateOdfiSummaries(file.getId());
        
        createSummarySheet(sheet, summaries, "Originating Bank (ODFI) Summary", 
                headerStyle, currencyStyle, totalStyle);
    }
    
    private void createRdfiSummarySheet(Workbook workbook, NachaFileEntity file,
                                       CellStyle headerStyle, CellStyle currencyStyle,
                                       CellStyle totalStyle) {
        Sheet sheet = workbook.createSheet("RDFI Summary");
        
        // Get RDFI summaries
        List<TransactionSummaryDTO> summaries = generateRdfiSummaries(file.getId());
        
        createSummarySheet(sheet, summaries, "Receiving Bank (RDFI) Summary", 
                headerStyle, currencyStyle, totalStyle);
    }
    
    private void createSummarySheet(Sheet sheet, List<TransactionSummaryDTO> summaries,
                                   String title, CellStyle headerStyle, 
                                   CellStyle currencyStyle, CellStyle totalStyle) {
        int rowNum = 0;
        
        // Title
        Row titleRow = sheet.createRow(rowNum++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue(title);
        titleCell.setCellStyle(headerStyle);
        sheet.addMergedRegion(new CellRangeAddress(rowNum - 1, rowNum - 1, 0, 7));
        rowNum++;
        
        // Headers
        Row headerRow = sheet.createRow(rowNum++);
        String[] headers = {"Routing Number", "Bank/Company", "Total Txns", 
                "Credits", "Debits", "Credit Amount", "Debit Amount", "Net Amount"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
        
        // Data rows
        BigDecimal totalCredits = BigDecimal.ZERO;
        BigDecimal totalDebits = BigDecimal.ZERO;
        
        for (TransactionSummaryDTO summary : summaries) {
            Row row = sheet.createRow(rowNum++);
            row.createCell(0).setCellValue(summary.getRoutingNumber());
            row.createCell(1).setCellValue(summary.getBankName());
            row.createCell(2).setCellValue(summary.getTotalTransactions());
            row.createCell(3).setCellValue(summary.getCreditCount());
            row.createCell(4).setCellValue(summary.getDebitCount());
            
            Cell creditCell = row.createCell(5);
            creditCell.setCellValue(summary.getTotalCreditAmount().doubleValue());
            creditCell.setCellStyle(currencyStyle);
            
            Cell debitCell = row.createCell(6);
            debitCell.setCellValue(summary.getTotalDebitAmount().doubleValue());
            debitCell.setCellStyle(currencyStyle);
            
            Cell netCell = row.createCell(7);
            netCell.setCellValue(summary.getNetAmount().doubleValue());
            netCell.setCellStyle(currencyStyle);
            
            totalCredits = totalCredits.add(summary.getTotalCreditAmount());
            totalDebits = totalDebits.add(summary.getTotalDebitAmount());
        }
        
        // Totals row
        rowNum++;
        Row totalRow = sheet.createRow(rowNum);
        Cell totalLabel = totalRow.createCell(0);
        totalLabel.setCellValue("TOTALS");
        totalLabel.setCellStyle(totalStyle);
        
        Cell totalCreditCell = totalRow.createCell(5);
        totalCreditCell.setCellValue(totalCredits.doubleValue());
        totalCreditCell.setCellStyle(totalStyle);
        
        Cell totalDebitCell = totalRow.createCell(6);
        totalDebitCell.setCellValue(totalDebits.doubleValue());
        totalDebitCell.setCellStyle(totalStyle);
        
        Cell totalNetCell = totalRow.createCell(7);
        totalNetCell.setCellValue(totalCredits.subtract(totalDebits).doubleValue());
        totalNetCell.setCellStyle(totalStyle);
        
        // Auto-size columns
        for (int i = 0; i < headers.length; i++) {
            sheet.autoSizeColumn(i);
        }
    }
    
    private void createReturnsSheet(Workbook workbook, NachaFileEntity file,
                                   CellStyle headerStyle, CellStyle currencyStyle) {
        Sheet sheet = workbook.createSheet("Returns");
        
        List<TransactionEntity> returns = transactionRepository.findReturnsByNachaFileId(file.getId());
        
        int rowNum = 0;
        
        // Title
        Row titleRow = sheet.createRow(rowNum++);
        Cell titleCell = titleRow.createCell(0);
        titleCell.setCellValue("Return Transactions");
        titleCell.setCellStyle(headerStyle);
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 6));
        rowNum++;
        
        // Headers
        Row headerRow = sheet.createRow(rowNum++);
        String[] headers = {"Trace Number", "Return Reason", "RDFI Routing", 
                "Account Number", "Individual Name", "Amount", "Trans Code"};
        for (int i = 0; i < headers.length; i++) {
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
        
        // Data rows
        for (TransactionEntity txn : returns) {
            Row row = sheet.createRow(rowNum++);
            row.createCell(0).setCellValue(txn.getTraceNumber());
            row.createCell(1).setCellValue(txn.getReturnReasonCode() != null ? txn.getReturnReasonCode() : "");
            row.createCell(2).setCellValue(txn.getRdfiRoutingNumber());
            row.createCell(3).setCellValue(txn.getAccountNumber());
            row.createCell(4).setCellValue(txn.getIndividualName());
            
            Cell amountCell = row.createCell(5);
            amountCell.setCellValue(txn.getAmount().doubleValue());
            amountCell.setCellStyle(currencyStyle);
            
            row.createCell(6).setCellValue(txn.getTransactionCode());
        }
        
        // Auto-size columns
        for (int i = 0; i < headers.length; i++) {
            sheet.autoSizeColumn(i);
        }
    }
    
    /**
     * Generate CSV reports (simplified version)
     */
    private List<byte[]> generateCsvReports(NachaFileEntity file, 
                                            ReportEntity.ReportType reportType,
                                            ReportEntity.GroupingType grouping) {
        List<byte[]> csvReports = new ArrayList<>();
        
        // This is a simplified CSV generation - you can expand this
        // For now, just generate a simple summary CSV
        StringBuilder csv = new StringBuilder();
        csv.append("File Name,Batches,Transactions,Credits,Debits,Net Amount\n");
        csv.append(String.format("%s,%d,%d,%.2f,%.2f,%.2f\n",
                file.getFileName(),
                file.getBatchCount(),
                file.getTotalEntryCount(),
                file.getTotalCreditAmount(),
                file.getTotalDebitAmount(),
                file.getNetAmount()));
        
        csvReports.add(csv.toString().getBytes());
        return csvReports;
    }
    
    // Helper methods for generating summaries
    
    private List<TransactionSummaryDTO> generateOdfiSummaries(Long fileId) {
        List<BatchEntity> batches = batchRepository.findByNachaFileId(fileId);
        
        Map<String, List<BatchEntity>> groupedBatches = batches.stream()
                .collect(Collectors.groupingBy(BatchEntity::getOdfiRoutingNumber));
        
        return groupedBatches.entrySet().stream()
                .map(entry -> createOdfiSummary(entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
    }
    
    private List<TransactionSummaryDTO> generateRdfiSummaries(Long fileId) {
        List<TransactionEntity> transactions = transactionRepository.findByNachaFileId(fileId);
        
        Map<String, List<TransactionEntity>> groupedTxns = transactions.stream()
                .collect(Collectors.groupingBy(TransactionEntity::getRdfiRoutingNumber));
        
        return groupedTxns.entrySet().stream()
                .map(entry -> createRdfiSummary(entry.getKey(), entry.getValue()))
                .collect(Collectors.toList());
    }
    
    private TransactionSummaryDTO createOdfiSummary(String routingNumber, List<BatchEntity> batches) {
        return TransactionSummaryDTO.builder()
                .routingNumber(routingNumber)
                .bankName(batches.get(0).getCompanyName())
                .totalTransactions(batches.stream().mapToInt(BatchEntity::getEntryCount).sum())
                .creditCount((int) batches.stream()
                        .flatMap(b -> b.getTransactions().stream())
                        .filter(TransactionEntity::getIsCredit).count())
                .debitCount((int) batches.stream()
                        .flatMap(b -> b.getTransactions().stream())
                        .filter(TransactionEntity::getIsDebit).count())
                .returnCount(batches.stream().mapToInt(BatchEntity::getReturnCount).sum())
                .totalCreditAmount(batches.stream()
                        .map(BatchEntity::getTotalCreditAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .totalDebitAmount(batches.stream()
                        .map(BatchEntity::getTotalDebitAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .netAmount(batches.stream()
                        .map(BatchEntity::getNetAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .build();
    }
    
    private TransactionSummaryDTO createRdfiSummary(String routingNumber, List<TransactionEntity> transactions) {
        return TransactionSummaryDTO.builder()
                .routingNumber(routingNumber)
                .bankName(transactions.get(0).getIndividualName())
                .totalTransactions(transactions.size())
                .creditCount((int) transactions.stream().filter(TransactionEntity::getIsCredit).count())
                .debitCount((int) transactions.stream().filter(TransactionEntity::getIsDebit).count())
                .returnCount((int) transactions.stream().filter(TransactionEntity::getIsReturn).count())
                .totalCreditAmount(transactions.stream()
                        .filter(TransactionEntity::getIsCredit)
                        .map(TransactionEntity::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .totalDebitAmount(transactions.stream()
                        .filter(TransactionEntity::getIsDebit)
                        .map(TransactionEntity::getAmount)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .netAmount(transactions.stream()
                        .map(t -> t.getIsCredit() ? t.getAmount() : t.getAmount().negate())
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .build();
    }
    
    // Styling helper methods
    
    private CellStyle createHeaderStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 12);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        return style;
    }
    
    private CellStyle createCurrencyStyle(Workbook workbook) {
        CellStyle style = workbook.createCellStyle();
        DataFormat format = workbook.createDataFormat();
        style.setDataFormat(format.getFormat("$#,##0.00"));
        return style;
    }
    
    private CellStyle createTotalStyle(Workbook workbook) {
        CellStyle style = createCurrencyStyle(workbook);
        Font font = workbook.createFont();
        font.setBold(true);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.LIGHT_YELLOW.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return style;
    }
    
    private void createLabelValueRow(Sheet sheet, int rowNum, String label, String value) {
        Row row = sheet.createRow(rowNum);
        row.createCell(0).setCellValue(label);
        row.createCell(1).setCellValue(value);
    }
    
    private void createCurrencyRow(Sheet sheet, int rowNum, String label, BigDecimal value, CellStyle style) {
        Row row = sheet.createRow(rowNum);
        row.createCell(0).setCellValue(label);
        Cell valueCell = row.createCell(1);
        valueCell.setCellValue(value.doubleValue());
        valueCell.setCellStyle(style);
    }
}
