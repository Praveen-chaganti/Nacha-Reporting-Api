package com.payments.nacha.repository;

import com.payments.nacha.entity.TransactionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface TransactionRepository extends JpaRepository<TransactionEntity, Long> {
    
    List<TransactionEntity> findByBatchId(Long batchId);
    
    List<TransactionEntity> findByRdfiRoutingNumber(String rdfiRoutingNumber);
    
    List<TransactionEntity> findByIsReturnTrue();
    
    List<TransactionEntity> findByReturnReasonCode(String returnReasonCode);
    
    @Query("SELECT t FROM TransactionEntity t WHERE t.batch.nachaFile.id = :fileId")
    List<TransactionEntity> findByNachaFileId(Long fileId);
    
    @Query("SELECT t FROM TransactionEntity t WHERE t.batch.nachaFile.id = :fileId AND t.isReturn = true")
    List<TransactionEntity> findReturnsByNachaFileId(Long fileId);
    
    @Query("SELECT DISTINCT t.rdfiRoutingNumber FROM TransactionEntity t WHERE t.batch.nachaFile.id = :fileId")
    List<String> findUniqueRdfiRoutingNumbersByFileId(Long fileId);
    
    @Query("SELECT COUNT(t) FROM TransactionEntity t WHERE t.batch.nachaFile.id = :fileId AND t.isReturn = true")
    Long countReturnsByFileId(Long fileId);
}
