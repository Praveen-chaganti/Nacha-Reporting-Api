package com.payments.nacha.dto;

import com.payments.nacha.entity.NachaFileEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadResponse {
    
    private Long fileId;
    private String fileName;
    private Long fileSize;
    private String fileHash;
    private NachaFileEntity.ProcessingStatus status;
    private LocalDateTime uploadedAt;
    private LocalDateTime processedAt;
    private String message;
    
    // Processing results
    private Integer batchCount;
    private Integer totalEntryCount;
    private Long totalReturnCount;
    private BigDecimal totalCreditAmount;
    private BigDecimal totalDebitAmount;
    private BigDecimal netAmount;
    
    // Generated reports
    private List<ReportInfo> reports;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ReportInfo {
        private Long reportId;
        private String reportName;
        private String reportType;
        private String format;
        private String downloadUrl;
        private Long fileSize;
        private LocalDateTime generatedAt;
    }
}
