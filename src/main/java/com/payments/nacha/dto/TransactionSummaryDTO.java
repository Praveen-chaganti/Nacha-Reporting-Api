package com.payments.nacha.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TransactionSummaryDTO {
    
    private String routingNumber;
    private String bankName;
    private String secCode;
    
    private Integer totalTransactions;
    private Integer creditCount;
    private Integer debitCount;
    private Integer returnCount;
    
    private BigDecimal totalCreditAmount;
    private BigDecimal totalDebitAmount;
    private BigDecimal totalReturnAmount;
    private BigDecimal netAmount;
}
