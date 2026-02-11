package com.payments.nacha.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "addenda_records")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddendaEntity {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", nullable = false)
    private TransactionEntity transaction;
    
    @Column(nullable = false, length = 3)
    private String addendaTypeCode;
    
    @Column(length = 500)
    private String paymentRelatedInformation;
    
    @Column(length = 10)
    private String addendaSequenceNumber;
    
    // For Return/NOC addenda (Type 99)
    @Column(length = 10)
    private String returnReasonCode;
    
    @Column(length = 20)
    private String originalEntryTraceNumber;
    
    @Column(length = 10)
    private String dateOfDeath;
    
    @Column(length = 10)
    private String originalRdfi;
    
    @Column(length = 500)
    private String addendaInformation;
}
