package com.payments.nacha.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "transactions", indexes = {
    @Index(name = "idx_transaction_rdfi", columnList = "rdfi_routing_number"),
    @Index(name = "idx_transaction_trace", columnList = "trace_number"),
    @Index(name = "idx_transaction_is_return", columnList = "is_return")
})
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "batch_id", nullable = false)
    private BatchEntity batch;
    
    @Column(nullable = false)
    private String transactionCode;
    
    @Column(nullable = false)
    private String rdfiRoutingNumber;
    
    @Column(nullable = false, length = 50)
    private String accountNumber;
    
    @Column(nullable = false, precision = 19, scale = 2)
    private BigDecimal amount;
    
    @Column(length = 50)
    private String individualIdentificationNumber;
    
    @Column(nullable = false, length = 100)
    private String individualName;
    
    @Column(length = 10)
    private String discretionaryData;
    
    @Column(nullable = false, unique = true)
    private String traceNumber;
    
    @Column(nullable = false)
    private Boolean isCredit;
    
    @Column(nullable = false)
    private Boolean isDebit;
    
    @Column(nullable = false)
    private Boolean isReturn;
    
    @Column(length = 10)
    private String returnReasonCode;
    
    @Column(nullable = false)
    private Boolean hasAddenda;
    
    // Addenda records (stored as JSON or separate table)
    @OneToMany(mappedBy = "transaction", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @Builder.Default
    private List<AddendaEntity> addendaRecords = new ArrayList<>();
    
    // Helper methods
    public void addAddenda(AddendaEntity addenda) {
        addendaRecords.add(addenda);
        addenda.setTransaction(this);
    }
}
