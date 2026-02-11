package com.payments.nacha.dto;

import com.payments.nacha.entity.ReportEntity;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FileUploadRequest {
    
    private ReportEntity.ReportFormat reportFormat;
    
    private ReportEntity.GroupingType grouping;
    
    private ReportEntity.ReportType reportType;
    
    private Boolean generateReportsImmediately;
    
    // Default values
    public ReportEntity.ReportFormat getReportFormat() {
        return reportFormat != null ? reportFormat : ReportEntity.ReportFormat.EXCEL;
    }
    
    public ReportEntity.GroupingType getGrouping() {
        return grouping != null ? grouping : ReportEntity.GroupingType.BOTH;
    }
    
    public ReportEntity.ReportType getReportType() {
        return reportType != null ? reportType : ReportEntity.ReportType.TRANSACTION_SUMMARY;
    }
    
    public Boolean getGenerateReportsImmediately() {
        return generateReportsImmediately != null ? generateReportsImmediately : true;
    }
}
