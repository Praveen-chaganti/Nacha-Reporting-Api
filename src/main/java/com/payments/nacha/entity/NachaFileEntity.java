package com.payments.nacha.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "nacha_files")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NachaFileEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @Column(nullable = false)
    private String fileName;
    
    @Column(nullable = false, unique = true)
    private String fileHash; // MD5 hash to prevent duplicate processing
    
    @Column(nullable = false)
    private Long fileSize;
    
    @Column(nullable = false)
    private LocalDateTime uploadedAt;
    
    @Column(nullable = false)
    private LocalDateTime processedAt;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ProcessingStatus status;
    
    private String errorMessage;
    
    // File Header Information
    private String immediateDestination;
    private String immediateOrigin;
    private String immediateDestinationName;
    private String immediateOriginName;
    
    // Statistics
    private Integer batchCount;
    private Integer totalEntryCount;
    private Long totalReturnCount;
    
    @Column(precision = 19, scale = 2)
    private BigDecimal totalCreditAmount;
    
    @Column(precision = 19, scale = 2)
    private BigDecimal totalDebitAmount;
    
    @Column(precision = 19, scale = 2)
    private BigDecimal netAmount;
    
    // Relationships
    @OneToMany(mappedBy = "nachaFile", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<BatchEntity> batches = new ArrayList<>();
    
    @OneToMany(mappedBy = "nachaFile", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<ReportEntity> reports = new ArrayList<>();
    
    // Original file storage path
    private String storagePath;
    
    public enum ProcessingStatus {
        UPLOADED,
        PROCESSING,
        COMPLETED,
        FAILED
    }
    
    // Helper methods
    public void addBatch(BatchEntity batch) {
        batches.add(batch);
        batch.setNachaFile(this);
    }
    
    public void addReport(ReportEntity report) {
        reports.add(report);
        report.setNachaFile(this);
    }
}
