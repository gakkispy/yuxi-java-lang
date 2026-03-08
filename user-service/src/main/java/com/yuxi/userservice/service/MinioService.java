package com.yuxi.userservice.service;

import java.io.InputStream;
import java.util.UUID;

import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import io.minio.MinioClient;
import io.minio.PutObjectArgs;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * MinIO Service for File Storage
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class MinioService {
    
    private final MinioClient minioClient;
    
    @Value("${minio.bucket-name:yuxi-know}")
    private String bucketName;
    
    @Value("${minio.endpoint}")
    private String minioEndpoint;
    
    /**
     * Upload file to MinIO
     */
    public String uploadFile(MultipartFile file, String folder) {
        try {
            String originalFilename = file.getOriginalFilename();
            String extension = "";
            if (originalFilename != null && originalFilename.contains(".")) {
                extension = originalFilename.substring(originalFilename.lastIndexOf("."));
            }
            
            String objectName = folder + "/" + UUID.randomUUID() + extension;
            
            try (InputStream inputStream = file.getInputStream()) {
                minioClient.putObject(
                    PutObjectArgs.builder()
                        .bucket(bucketName)
                        .object(objectName)
                        .stream(inputStream, file.getSize(), -1)
                        .contentType(file.getContentType())
                        .build()
                );
            }
            
            String fileUrl = minioEndpoint + "/" + bucketName + "/" + objectName;
            log.info("File uploaded to MinIO: {}", fileUrl);
            return fileUrl;
            
        } catch (Exception e) {
            log.error("Failed to upload file to MinIO: {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.FILE_UPLOAD_FAILED,
                "Failed to upload file: " + e.getMessage());
        }
    }
    
    /**
     * Upload avatar specifically
     */
    public String uploadAvatar(MultipartFile file) {
        // Validate file type
        String contentType = file.getContentType();
        if (contentType == null || !contentType.startsWith("image/")) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, 
                "Only image files are allowed for avatars");
        }
        
        // Validate file size (max 5MB)
        if (file.getSize() > 5 * 1024 * 1024) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, 
                "Avatar file size must not exceed 5MB");
        }
        
        return uploadFile(file, "avatars");
    }
}
