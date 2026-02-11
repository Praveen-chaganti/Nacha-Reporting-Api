package com.payments.nacha.controller;

import com.payments.nacha.entity.ReportEntity;
import com.payments.nacha.exception.ResourceNotFoundException;
import com.payments.nacha.repository.ReportRepository;
import com.payments.nacha.service.FileStorageService;
import com.payments.nacha.service.ReportGenerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.nio.file.Paths;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
@Tag(name = "Report Management", description = "APIs for managing and downloading reports")
@RequiredArgsConstructor
@Slf4j
public class ReportController {
    
    private final ReportRepository reportRepository;
    private final FileStorageService fileStorageService;
    private final ReportGenerationService reportGenerationService;
    
    @PostMapping("/generate/{fileId}")
    @Operation(summary = "Generate reports for a file", 
               description = "Generate new reports for an already processed NACHA file")
    public ResponseEntity<List<ReportEntity>> generateReports(
            @PathVariable Long fileId,
            @RequestParam(value = "reportType", defaultValue = "TRANSACTION_SUMMARY") String reportType,
            @RequestParam(value = "format", defaultValue = "EXCEL") String format,
            @RequestParam(value = "grouping", defaultValue = "BOTH") String grouping) {
        
        List<ReportEntity> reports = reportGenerationService.generateReports(
                fileId,
                ReportEntity.ReportType.valueOf(reportType.toUpperCase()),
                ReportEntity.ReportFormat.valueOf(format.toUpperCase()),
                ReportEntity.GroupingType.valueOf(grouping.toUpperCase())
        );
        
        return ResponseEntity.ok(reports);
    }
    
    @GetMapping("/{reportId}")
    @Operation(summary = "Get report details", 
               description = "Get metadata about a specific report")
    public ResponseEntity<ReportEntity> getReportDetails(@PathVariable Long reportId) {
        ReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report", "id", reportId));
        
        return ResponseEntity.ok(report);
    }
    
    @GetMapping("/{reportId}/download")
    @Operation(summary = "Download a report", 
               description = "Download the generated report file (Excel, CSV, or PDF)")
    public ResponseEntity<Resource> downloadReport(@PathVariable Long reportId) {
        ReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report", "id", reportId));
        
        log.info("Downloading report: {}", report.getReportName());
        
        // Get the filename from storage path
        String filename = Paths.get(report.getStoragePath()).getFileName().toString();
        Resource resource = fileStorageService.loadFileAsResource(filename, true);
        
        // Determine content type based on format
        String contentType = getContentType(report.getFormat());
        
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contentType))
                .header(HttpHeaders.CONTENT_DISPOSITION, 
                       "attachment; filename=\"" + report.getReportName() + "\"")
                .body(resource);
    }
    
    @GetMapping("/file/{fileId}")
    @Operation(summary = "Get all reports for a file", 
               description = "Retrieve all reports generated for a specific NACHA file")
    public ResponseEntity<List<ReportEntity>> getReportsForFile(@PathVariable Long fileId) {
        List<ReportEntity> reports = reportRepository.findByNachaFileId(fileId);
        return ResponseEntity.ok(reports);
    }
    
    @DeleteMapping("/{reportId}")
    @Operation(summary = "Delete a report", 
               description = "Delete a generated report from the system")
    public ResponseEntity<Void> deleteReport(@PathVariable Long reportId) {
        ReportEntity report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ResourceNotFoundException("Report", "id", reportId));
        
        // Delete physical file
        fileStorageService.deleteFile(report.getStoragePath());
        
        // Delete from database
        reportRepository.delete(report);
        
        log.info("Deleted report ID: {}", reportId);
        return ResponseEntity.noContent().build();
    }
    
    private String getContentType(ReportEntity.ReportFormat format) {
        switch (format) {
            case EXCEL:
                return "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case CSV:
                return "text/csv";
            case PDF:
                return "application/pdf";
            default:
                return "application/octet-stream";
        }
    }
}
