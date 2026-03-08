package com.yuxi.chatservice.service;

import java.awt.image.BufferedImage;
import java.util.Base64;
import java.util.Set;

import javax.imageio.ImageIO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.yuxi.chatservice.dto.ImageUploadResponseDto;

@Service
public class ImageUploadService {

    private static final Set<String> ALLOWED_MIME_TYPES = Set.of(
        "image/png", "image/jpeg", "image/jpg", "image/webp", "image/gif"
    );

    @Value("${chat.image.max-size-bytes:10485760}")
    private long maxImageSizeBytes;

    public ImageUploadResponseDto uploadImage(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            return ImageUploadResponseDto.builder().success(false).error("file is required").build();
        }

        String rawContentType = file.getContentType();
        String contentType = rawContentType == null ? "" : rawContentType.toLowerCase();
        if (!ALLOWED_MIME_TYPES.contains(contentType)) {
            return ImageUploadResponseDto.builder().success(false).error("只支持图片文件上传").build();
        }

        if (file.getSize() > maxImageSizeBytes) {
            return ImageUploadResponseDto.builder().success(false).error("图片大小超出限制").build();
        }

        try {
            byte[] bytes = file.getBytes();
            BufferedImage image = ImageIO.read(file.getInputStream());

            String base64 = Base64.getEncoder().encodeToString(bytes);
            return ImageUploadResponseDto.builder()
                .success(true)
                .imageContent(base64)
                .thumbnailContent(null)
                .width(image != null ? image.getWidth() : null)
                .height(image != null ? image.getHeight() : null)
                .format(resolveFormat(contentType))
                .mimeType(contentType)
                .sizeBytes(file.getSize())
                .build();
        } catch (Exception e) {
            return ImageUploadResponseDto.builder().success(false).error("图片处理失败: " + e.getMessage()).build();
        }
    }

    private String resolveFormat(String contentType) {
        int slash = contentType.indexOf('/');
        if (slash < 0 || slash == contentType.length() - 1) {
            return null;
        }
        return contentType.substring(slash + 1);
    }
}
