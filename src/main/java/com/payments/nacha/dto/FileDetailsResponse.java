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
public class FileDetailsResponse {
    
    private Long id;
    private String fileName;
    private Long fileSize;
    private NachaFileEntity.ProcessingStatus status;
    private LocalDateTime uploadedAt;
    private LocalDateTime processedAt;
    
    // File header info
    private String immediateDestination;
    private String immediateOrigin;
    private String immediateDestinationName;
    private String immediateOriginName;
    
    // Statistics
    private Integer batchCount;
    private Integer totalEntryCount;
    private Long totalReturnCount;
    private BigDecimal totalCreditAmount;
    private BigDecimal totalDebitAmount;
    private BigDecimal netAmount;
    
    // Batches
    private List<BatchSummary> batches;
    
    // Reports
    private List<FileUploadResponse.ReportInfo> reports;
    
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class BatchSummary {
        private Long id;
        private String batchNumber;
        private String companyName;
        private String secCode;
        private String odfiRoutingNumber;
        private Integer entryCount;
        private Integer returnCount;
        private BigDecimal totalCreditAmount;
        private BigDecimal totalDebitAmount;
        private BigDecimal netAmount;
    }
}
