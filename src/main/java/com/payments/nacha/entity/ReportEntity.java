package com.payments.nacha.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Table(name = "reports", indexes = {
    @Index(name = "idx_report_file", columnList = "nacha_file_id"),
    @Index(name = "idx_report_type", columnList = "report_type")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReportEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nacha_file_id", nullable = false)
    private NachaFileEntity nachaFile;
    
    @Column(nullable = false)
    private String reportName;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReportType reportType;
    
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReportFormat format;
    
    @Enumerated(EnumType.STRING)
    private GroupingType grouping;
    
    @Column(nullable = false)
    private String storagePath;
    
    @Column(nullable = false)
    private Long fileSize;
    
    @Column(nullable = false)
    private LocalDateTime generatedAt;
    
    private String downloadUrl;
    
    public enum ReportType {
        TRANSACTION_SUMMARY,
        SETTLEMENT_REPORT,
        RETURN_REPORT,
        DETAILED_TRANSACTION
    }
    
    public enum ReportFormat {
        CSV,
        EXCEL,
        PDF
    }
    
    public enum GroupingType {
        ODFI,
        RDFI,
        BOTH,
        NONE
    }
}
