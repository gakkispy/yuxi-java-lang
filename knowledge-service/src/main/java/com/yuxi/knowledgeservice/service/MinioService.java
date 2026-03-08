package com.yuxi.knowledgeservice.service;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.HexFormat;

import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.yuxi.knowledgeservice.config.MinioConfig;

import io.minio.BucketExistsArgs;
import io.minio.GetObjectArgs;
import io.minio.MakeBucketArgs;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import io.minio.RemoveObjectArgs;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * MinIO Storage Service
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class MinioService {
    
    private final MinioClient minioClient;
    private final MinioConfig minioConfig;
    private static final long MAX_FILE_SIZE = 100 * 1024 * 1024; // 100MB
    private static final DateTimeFormatter DATE_FORMATTER = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    
    /**
     * Upload file to MinIO
     */
    public String uploadFile(String dbId, String fileId, String fileName, 
                            InputStream inputStream, long fileSize, String contentType) throws Exception {
        
        if (fileSize > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("File size exceeds maximum limit of 100MB");
        }
        
        // Ensure bucket exists
        ensureBucketExists();
        
        // Generate object path: {dbId}/{yyyy-MM-dd}/{fileId}_{fileName}
        String objectPath = generateObjectPath(dbId, fileId, fileName);
        
        try {
            minioClient.putObject(
                PutObjectArgs.builder()
                    .bucket(minioConfig.getBucketName())
                    .object(objectPath)
                    .stream(inputStream, fileSize, -1)
                    .contentType(contentType)
                    .build()
            );
            
            log.info("File uploaded to MinIO: bucket={}, path={}", minioConfig.getBucketName(), objectPath);
            return objectPath;
            
        } catch (Exception e) {
            log.error("Failed to upload file to MinIO: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to upload file to storage", e);
        }
    }
    
    /**
     * Upload file from MultipartFile
     */
    public String uploadMultipartFile(String dbId, String fileId, MultipartFile file) throws Exception {
        return uploadFile(
            dbId, 
            fileId, 
            file.getOriginalFilename(),
            file.getInputStream(),
            file.getSize(),
            file.getContentType()
        );
    }
    
    /**
     * Download file from MinIO
     */
    public InputStream downloadFile(String objectPath) throws Exception {
        try {
            return minioClient.getObject(
                GetObjectArgs.builder()
                    .bucket(minioConfig.getBucketName())
                    .object(objectPath)
                    .build()
            );
        } catch (Exception e) {
            log.error("Failed to download file from MinIO: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to download file from storage", e);
        }
    }
    
    /**
     * Delete file from MinIO
     */
    public void deleteFile(String objectPath) throws Exception {
        try {
            minioClient.removeObject(
                RemoveObjectArgs.builder()
                    .bucket(minioConfig.getBucketName())
                    .object(objectPath)
                    .build()
            );
            log.info("File deleted from MinIO: path={}", objectPath);
        } catch (Exception e) {
            log.error("Failed to delete file from MinIO: {}", e.getMessage(), e);
            throw new RuntimeException("Failed to delete file from storage", e);
        }
    }
    
    /**
     * Calculate SHA-256 hash of file
     */
    public static String calculateHash(InputStream inputStream) throws IOException, NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] buffer = new byte[8192];
        int bytesRead;
        
        while ((bytesRead = inputStream.read(buffer)) != -1) {
            digest.update(buffer, 0, bytesRead);
        }
        
        byte[] hashBytes = digest.digest();
        return HexFormat.of().formatHex(hashBytes);
    }
    
    /**
     * Calculate hash from MultipartFile
     */
    public static String calculateHash(MultipartFile file) throws IOException, NoSuchAlgorithmException {
        try (InputStream inputStream = file.getInputStream()) {
            return calculateHash(inputStream);
        }
    }
    
    /**
     * Ensure bucket exists, create if not
     */
    private void ensureBucketExists() throws Exception {
        try {
            boolean exists = minioClient.bucketExists(
                BucketExistsArgs.builder()
                    .bucket(minioConfig.getBucketName())
                    .build()
            );
            
            if (!exists) {
                minioClient.makeBucket(
                    MakeBucketArgs.builder()
                        .bucket(minioConfig.getBucketName())
                        .build()
                );
                log.info("Created MinIO bucket: {}", minioConfig.getBucketName());
            }
        } catch (Exception e) {
            log.error("Failed to ensure bucket exists: {}", e.getMessage(), e);
            throw e;
        }
    }
    
    /**
     * Generate object path: {dbId}/{yyyy-MM-dd}/{fileId}_{fileName}
     */
    private String generateObjectPath(String dbId, String fileId, String fileName) {
        String date = LocalDate.now().format(DATE_FORMATTER);
        return String.format("%s/%s/%s_%s", dbId, date, fileId, fileName);
    }
}
