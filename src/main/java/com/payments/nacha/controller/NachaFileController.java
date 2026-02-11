package com.payments.nacha.controller;

import com.payments.nacha.dto.*;
import com.payments.nacha.service.NachaProcessingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/files")
@Tag(name = "NACHA File Processing", description = "APIs for uploading and processing NACHA files")
@RequiredArgsConstructor
@Slf4j
public class NachaFileController {
    
    private final NachaProcessingService processingService;
    
    @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Upload and process a NACHA file", 
               description = "Upload a NACHA/ACH file for processing. The file will be parsed, validated, and stored in the database. Reports can be generated immediately or on-demand.")
    public ResponseEntity<FileUploadResponse> uploadFile(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "reportFormat", required = false) String reportFormat,
            @RequestParam(value = "grouping", required = false) String grouping,
            @RequestParam(value = "reportType", required = false) String reportType,
            @RequestParam(value = "generateReports", required = false, defaultValue = "true") Boolean generateReports) {
        
        log.info("Received file upload request: {}", file.getOriginalFilename());
        
        FileUploadRequest request = FileUploadRequest.builder()
                .reportFormat(reportFormat != null ? 
                        com.payments.nacha.entity.ReportEntity.ReportFormat.valueOf(reportFormat.toUpperCase()) : null)
                .grouping(grouping != null ? 
                        com.payments.nacha.entity.ReportEntity.GroupingType.valueOf(grouping.toUpperCase()) : null)
                .reportType(reportType != null ? 
                        com.payments.nacha.entity.ReportEntity.ReportType.valueOf(reportType.toUpperCase()) : null)
                .generateReportsImmediately(generateReports)
                .build();
        
        FileUploadResponse response = processingService.processFile(file, request);
        
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
    
    @GetMapping
    @Operation(summary = "Get all processed files", 
               description = "Retrieve a list of all NACHA files that have been uploaded and processed")
    public ResponseEntity<List<FileUploadResponse>> getAllFiles() {
        List<FileUploadResponse> files = processingService.getAllFiles();
        return ResponseEntity.ok(files);
    }
    
    @GetMapping("/{fileId}")
    @Operation(summary = "Get file details", 
               description = "Retrieve detailed information about a specific NACHA file including batches and transactions")
    public ResponseEntity<FileDetailsResponse> getFileDetails(@PathVariable Long fileId) {
        FileDetailsResponse details = processingService.getFileDetails(fileId);
        return ResponseEntity.ok(details);
    }
    
    @GetMapping("/{fileId}/summary")
    @Operation(summary = "Get transaction summaries", 
               description = "Get transaction summaries grouped by ODFI or RDFI")
    public ResponseEntity<List<TransactionSummaryDTO>> getTransactionSummaries(
            @PathVariable Long fileId,
            @RequestParam(value = "groupBy", defaultValue = "ODFI") String groupBy) {
        
        List<TransactionSummaryDTO> summaries = processingService.getTransactionSummaries(fileId, groupBy);
        return ResponseEntity.ok(summaries);
    }
    
    @DeleteMapping("/{fileId}")
    @Operation(summary = "Delete a processed file", 
               description = "Delete a NACHA file and all associated data from the system")
    public ResponseEntity<Void> deleteFile(@PathVariable Long fileId) {
        processingService.deleteFile(fileId);
        return ResponseEntity.noContent().build();
    }
}
