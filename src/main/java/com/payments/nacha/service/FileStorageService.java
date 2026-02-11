package com.payments.nacha.service;

import com.payments.nacha.exception.FileProcessingException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.IOException;
import java.io.InputStream;
import java.net.MalformedURLException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Service
@Slf4j
public class FileStorageService {
    
    @Value("${app.storage.uploads-dir:uploads}")
    private String uploadsDir;
    
    @Value("${app.storage.reports-dir:reports}")
    private String reportsDir;
    
    private Path uploadLocation;
    private Path reportLocation;
    
    @PostConstruct
    public void init() {
        try {
            uploadLocation = Paths.get(uploadsDir).toAbsolutePath().normalize();
            reportLocation = Paths.get(reportsDir).toAbsolutePath().normalize();
            
            Files.createDirectories(uploadLocation);
            Files.createDirectories(reportLocation);
            
            log.info("File storage initialized - Uploads: {}, Reports: {}", 
                    uploadLocation, reportLocation);
        } catch (IOException e) {
            throw new FileProcessingException("Could not create storage directories", e);
        }
    }
    
    /**
     * Store uploaded NACHA file
     */
    public StoredFileInfo storeUploadedFile(MultipartFile file) {
        String originalFilename = StringUtils.cleanPath(file.getOriginalFilename());
        
        try {
            // Validate filename
            if (originalFilename.contains("..")) {
                throw new FileProcessingException("Invalid file path: " + originalFilename);
            }
            
            // Generate unique filename with timestamp
            String timestamp = String.valueOf(System.currentTimeMillis());
            String filename = timestamp + "_" + originalFilename;
            Path targetLocation = uploadLocation.resolve(filename);
            
            // Calculate file hash
            String fileHash = calculateFileHash(file.getInputStream());
            
            // Copy file
            Files.copy(file.getInputStream(), targetLocation, StandardCopyOption.REPLACE_EXISTING);
            
            log.info("Stored file: {} (size: {} bytes, hash: {})", 
                    filename, file.getSize(), fileHash);
            
            return StoredFileInfo.builder()
                    .filename(filename)
                    .originalFilename(originalFilename)
                    .storagePath(targetLocation.toString())
                    .fileSize(file.getSize())
                    .fileHash(fileHash)
                    .build();
                    
        } catch (IOException e) {
            throw new FileProcessingException("Failed to store file: " + originalFilename, e);
        }
    }
    
    /**
     * Store generated report
     */
    public String storeReport(String reportName, byte[] content) {
        try {
            Path targetLocation = reportLocation.resolve(reportName);
            Files.write(targetLocation, content);
            
            log.info("Stored report: {} (size: {} bytes)", reportName, content.length);
            return targetLocation.toString();
            
        } catch (IOException e) {
            throw new FileProcessingException("Failed to store report: " + reportName, e);
        }
    }
    
    /**
     * Load file as Resource
     */
    public Resource loadFileAsResource(String filename, boolean isReport) {
        try {
            Path filePath = (isReport ? reportLocation : uploadLocation).resolve(filename).normalize();
            Resource resource = new UrlResource(filePath.toUri());
            
            if (resource.exists()) {
                return resource;
            } else {
                throw new FileProcessingException("File not found: " + filename);
            }
        } catch (MalformedURLException e) {
            throw new FileProcessingException("File not found: " + filename, e);
        }
    }
    
    /**
     * Get input stream for uploaded file
     */
    public InputStream getUploadedFileStream(String storagePath) {
        try {
            Path path = Paths.get(storagePath);
            return Files.newInputStream(path);
        } catch (IOException e) {
            throw new FileProcessingException("Failed to read file: " + storagePath, e);
        }
    }
    
    /**
     * Calculate MD5 hash of file
     */
    private String calculateFileHash(InputStream inputStream) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] buffer = new byte[8192];
            int bytesRead;
            
            while ((bytesRead = inputStream.read(buffer)) != -1) {
                md.update(buffer, 0, bytesRead);
            }
            
            byte[] digest = md.digest();
            return HexFormat.of().formatHex(digest);
            
        } catch (NoSuchAlgorithmException | IOException e) {
            throw new FileProcessingException("Failed to calculate file hash", e);
        }
    }
    
    /**
     * Delete file
     */
    public void deleteFile(String storagePath) {
        try {
            Path path = Paths.get(storagePath);
            Files.deleteIfExists(path);
            log.info("Deleted file: {}", storagePath);
        } catch (IOException e) {
            log.error("Failed to delete file: {}", storagePath, e);
        }
    }
    
    @lombok.Data
    @lombok.Builder
    public static class StoredFileInfo {
        private String filename;
        private String originalFilename;
        private String storagePath;
        private Long fileSize;
        private String fileHash;
    }
}
