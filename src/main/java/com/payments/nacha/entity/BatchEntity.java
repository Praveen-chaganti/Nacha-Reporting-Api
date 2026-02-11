package com.payments.nacha.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "batches", indexes = {
    @Index(name = "idx_batch_odfi", columnList = "odfi_routing_number"),
    @Index(name = "idx_batch_sec_code", columnList = "sec_code")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BatchEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nacha_file_id", nullable = false)
    private NachaFileEntity nachaFile;
    
    @Column(nullable = false)
    private String batchNumber;
    
    // Batch Header Information
    @Column(nullable = false)
    private String serviceClassCode;
    
    @Column(nullable = false, length = 100)
    private String companyName;
    
    @Column(length = 100)
    private String companyDiscretionaryData;
    
    @Column(nullable = false)
    private String companyIdentification;
    
    @Column(nullable = false, length = 3)
    private String secCode;
    
    @Column(length = 50)
    private String companyEntryDescription;
    
    private LocalDate effectiveEntryDate;
    
    @Column(nullable = false)
    private String odfiRoutingNumber;
    
    // Statistics
    private Integer entryCount;
    private Integer returnCount;
    
    @Column(precision = 19, scale = 2)
    private BigDecimal totalCreditAmount;
    
    @Column(precision = 19, scale = 2)
    private BigDecimal totalDebitAmount;
    
    @Column(precision = 19, scale = 2)
    private BigDecimal netAmount;
    
    // Relationships
    @OneToMany(mappedBy = "batch", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<TransactionEntity> transactions = new ArrayList<>();
    
    // Helper methods
    public void addTransaction(TransactionEntity transaction) {
        transactions.add(transaction);
        transaction.setBatch(this);
    }
}
