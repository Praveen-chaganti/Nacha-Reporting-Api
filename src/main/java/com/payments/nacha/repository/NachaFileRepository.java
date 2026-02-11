package com.payments.nacha.repository;

import com.payments.nacha.entity.NachaFileEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface NachaFileRepository extends JpaRepository<NachaFileEntity, Long> {
    
    Optional<NachaFileEntity> findByFileHash(String fileHash);
    
    List<NachaFileEntity> findByStatus(NachaFileEntity.ProcessingStatus status);
    
    List<NachaFileEntity> findByUploadedAtBetween(LocalDateTime start, LocalDateTime end);
    
    @Query("SELECT n FROM NachaFileEntity n WHERE n.fileName LIKE %:keyword% OR n.immediateOriginName LIKE %:keyword%")
    List<NachaFileEntity> searchByKeyword(String keyword);
    
    @Query("SELECT n FROM NachaFileEntity n ORDER BY n.uploadedAt DESC")
    List<NachaFileEntity> findAllOrderByUploadedAtDesc();
}
