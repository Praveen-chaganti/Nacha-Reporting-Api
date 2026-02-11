package com.payments.nacha.repository;

import com.payments.nacha.entity.BatchEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface BatchRepository extends JpaRepository<BatchEntity, Long> {
    
    List<BatchEntity> findByNachaFileId(Long nachaFileId);
    
    List<BatchEntity> findByOdfiRoutingNumber(String odfiRoutingNumber);
    
    List<BatchEntity> findBySecCode(String secCode);
    
    @Query("SELECT DISTINCT b.odfiRoutingNumber FROM BatchEntity b")
    List<String> findAllUniqueOdfiRoutingNumbers();
    
    @Query("SELECT b FROM BatchEntity b WHERE b.nachaFile.id = :fileId ORDER BY b.batchNumber")
    List<BatchEntity> findByNachaFileIdOrderByBatchNumber(Long fileId);
}
