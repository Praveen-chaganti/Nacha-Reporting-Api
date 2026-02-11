package com.payments.nacha.service;

import com.payments.nacha.entity.*;
import com.payments.nacha.exception.FileProcessingException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

@Service
@Slf4j
public class NachaParserService {
    
    private static final int RECORD_LENGTH = 94;
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyMMdd");
    
    /**
     * Parse NACHA file from input stream and convert to entity structure
     */
    public ParsedNachaData parse(InputStream inputStream, String fileName) throws IOException {
        log.info("Parsing NACHA file: {}", fileName);
        
        ParsedNachaData data = new ParsedNachaData();
        data.setFileName(fileName);
        
        List<BatchEntity> batches = new ArrayList<>();
        BatchEntity currentBatch = null;
        TransactionEntity currentTransaction = null;
        
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(inputStream))) {
            String line;
            int lineNumber = 0;
            
            while ((line = reader.readLine()) != null) {
                lineNumber++;
                
                if (line.length() != RECORD_LENGTH) {
                    log.warn("Line {} has invalid length: {} (expected {})", 
                            lineNumber, line.length(), RECORD_LENGTH);
                    continue;
                }
                
                String recordTypeCode = line.substring(0, 1);
                
                try {
                    switch (recordTypeCode) {
                        case "1": // File Header
                            parseFileHeader(line, data);
                            break;
                            
                        case "5": // Batch Header
                            currentBatch = parseBatchHeader(line);
                            break;
                            
                        case "6": // Entry Detail
                            currentTransaction = parseEntryDetail(line);
                            if (currentBatch != null) {
                                currentBatch.addTransaction(currentTransaction);
                            }
                            break;
                            
                        case "7": // Addenda
                            AddendaEntity addenda = parseAddendaRecord(line);
                            if (currentTransaction != null) {
                                currentTransaction.addAddenda(addenda);
                                
                                // Check if this is a return addenda
                                if ("99".equals(addenda.getAddendaTypeCode())) {
                                    currentTransaction.setIsReturn(true);
                                    currentTransaction.setReturnReasonCode(addenda.getReturnReasonCode());
                                }
                            }
                            break;
                            
                        case "8": // Batch Control
                            if (currentBatch != null) {
                                parseBatchControl(line, currentBatch);
                                batches.add(currentBatch);
                                currentBatch = null;
                            }
                            break;
                            
                        case "9": // File Control
                            parseFileControl(line, data);
                            break;
                    }
                } catch (Exception e) {
                    log.error("Error parsing line {}: {}", lineNumber, e.getMessage());
                    throw new FileProcessingException("Error parsing line " + lineNumber, e);
                }
            }
        }
        
        data.setBatches(batches);
        calculateStatistics(data);
        
        log.info("Parsed {} batches with {} total entries", 
                data.getBatchCount(), data.getTotalEntryCount());
        
        return data;
    }
    
    private void parseFileHeader(String line, ParsedNachaData data) {
        data.setImmediateDestination(line.substring(3, 13).trim());
        data.setImmediateOrigin(line.substring(13, 23).trim());
        data.setImmediateDestinationName(line.substring(40, 63).trim());
        data.setImmediateOriginName(line.substring(63, 86).trim());
    }
    
    private BatchEntity parseBatchHeader(String line) {
        String secCodeStr = line.substring(50, 53).trim();
        String odfi = line.substring(79, 87);
        
        return BatchEntity.builder()
                .serviceClassCode(line.substring(1, 4))
                .companyName(line.substring(4, 20).trim())
                .companyDiscretionaryData(line.substring(20, 40).trim())
                .companyIdentification(line.substring(40, 50).trim())
                .secCode(secCodeStr)
                .companyEntryDescription(line.substring(53, 63).trim())
                .effectiveEntryDate(parseDate(line.substring(69, 75)))
                .odfiRoutingNumber(odfi + calculateCheckDigit(odfi))
                .batchNumber(line.substring(87, 94))
                .transactions(new ArrayList<>())
                .build();
    }
    
    private TransactionEntity parseEntryDetail(String line) {
        String transCode = line.substring(1, 3);
        String rdfi = line.substring(3, 11);
        String checkDigit = line.substring(11, 12);
        BigDecimal amountCents = new BigDecimal(line.substring(29, 39));
        BigDecimal amountDollars = amountCents.divide(new BigDecimal("100"));
        
        boolean isCredit = transCode.endsWith("2") || transCode.endsWith("3");
        boolean isDebit = transCode.endsWith("7") || transCode.endsWith("8");
        
        return TransactionEntity.builder()
                .transactionCode(transCode)
                .rdfiRoutingNumber(rdfi + checkDigit)
                .accountNumber(line.substring(12, 29).trim())
                .amount(amountDollars)
                .individualIdentificationNumber(line.substring(39, 54).trim())
                .individualName(line.substring(54, 76).trim())
                .discretionaryData(line.substring(76, 78).trim())
                .traceNumber(line.substring(79, 94))
                .isCredit(isCredit)
                .isDebit(isDebit)
                .isReturn(false)
                .hasAddenda("1".equals(line.substring(78, 79)))
                .addendaRecords(new ArrayList<>())
                .build();
    }
    
    private AddendaEntity parseAddendaRecord(String line) {
        String addendaType = line.substring(1, 3);
        
        AddendaEntity.AddendaEntityBuilder builder = AddendaEntity.builder()
                .addendaTypeCode(addendaType);
        
        // Type 99 is for returns and NOCs
        if ("99".equals(addendaType)) {
            builder.returnReasonCode(line.substring(3, 6).trim())
                   .originalEntryTraceNumber(line.substring(6, 21).trim())
                   .dateOfDeath(line.substring(21, 27).trim())
                   .originalRdfi(line.substring(27, 35).trim())
                   .addendaInformation(line.substring(35, 79).trim());
        } else {
            // Standard addenda (Type 05, etc.)
            builder.paymentRelatedInformation(line.substring(3, 83).trim())
                   .addendaSequenceNumber(line.substring(83, 87));
        }
        
        return builder.build();
    }
    
    private void parseBatchControl(String line, BatchEntity batch) {
        BigDecimal debitCents = new BigDecimal(line.substring(20, 32));
        BigDecimal creditCents = new BigDecimal(line.substring(32, 44));
        
        batch.setTotalDebitAmount(debitCents.divide(new BigDecimal("100")));
        batch.setTotalCreditAmount(creditCents.divide(new BigDecimal("100")));
        batch.setNetAmount(batch.getTotalCreditAmount().subtract(batch.getTotalDebitAmount()));
        batch.setEntryCount(batch.getTransactions().size());
        batch.setReturnCount((int) batch.getTransactions().stream()
                .filter(TransactionEntity::getIsReturn).count());
    }
    
    private void parseFileControl(String line, ParsedNachaData data) {
        data.setBatchCount(Integer.parseInt(line.substring(1, 7)));
        data.setTotalEntryCount(Integer.parseInt(line.substring(13, 21)));
        
        BigDecimal debitCents = new BigDecimal(line.substring(31, 43));
        BigDecimal creditCents = new BigDecimal(line.substring(43, 55));
        
        data.setTotalDebitAmount(debitCents.divide(new BigDecimal("100")));
        data.setTotalCreditAmount(creditCents.divide(new BigDecimal("100")));
        data.setNetAmount(data.getTotalCreditAmount().subtract(data.getTotalDebitAmount()));
    }
    
    private void calculateStatistics(ParsedNachaData data) {
        long returnCount = data.getBatches().stream()
                .flatMap(batch -> batch.getTransactions().stream())
                .filter(TransactionEntity::getIsReturn)
                .count();
        data.setTotalReturnCount(returnCount);
    }
    
    private LocalDate parseDate(String dateStr) {
        try {
            return LocalDate.parse(dateStr, DATE_FORMATTER);
        } catch (Exception e) {
            log.warn("Failed to parse date: {}", dateStr);
            return null;
        }
    }
    
    private String calculateCheckDigit(String routingNumber) {
        if (routingNumber.length() != 8) {
            return "0";
        }
        
        int[] weights = {3, 7, 1, 3, 7, 1, 3, 7};
        int sum = 0;
        
        for (int i = 0; i < 8; i++) {
            sum += Character.getNumericValue(routingNumber.charAt(i)) * weights[i];
        }
        
        int checkDigit = (10 - (sum % 10)) % 10;
        return String.valueOf(checkDigit);
    }
    
    /**
     * Container for parsed NACHA data before persisting
     */
    @lombok.Data
    public static class ParsedNachaData {
        private String fileName;
        private String immediateDestination;
        private String immediateOrigin;
        private String immediateDestinationName;
        private String immediateOriginName;
        private Integer batchCount;
        private Integer totalEntryCount;
        private Long totalReturnCount;
        private BigDecimal totalCreditAmount;
        private BigDecimal totalDebitAmount;
        private BigDecimal netAmount;
        private List<BatchEntity> batches;
    }
}
