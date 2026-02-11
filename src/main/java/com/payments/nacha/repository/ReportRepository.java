package com.payments.nacha.repository;

import com.payments.nacha.entity.ReportEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReportRepository extends JpaRepository<ReportEntity, Long> {
    
    List<ReportEntity> findByNachaFileId(Long nachaFileId);
    
    List<ReportEntity> findByReportType(ReportEntity.ReportType reportType);
    
    List<ReportEntity> findByNachaFileIdAndReportType(Long nachaFileId, ReportEntity.ReportType reportType);
}
