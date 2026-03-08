package com.yuxi.chatservice.service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import com.yuxi.api.agent.dto.Attachment;
import com.yuxi.chatservice.dto.AttachmentLimitsDto;
import com.yuxi.chatservice.dto.AttachmentListResponseDto;
import com.yuxi.chatservice.dto.AttachmentResponseDto;
import com.yuxi.chatservice.entity.ChatThreadAttachment;
import com.yuxi.chatservice.repository.ChatSessionRepository;
import com.yuxi.chatservice.repository.ChatThreadAttachmentRepository;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;
import com.yuxi.common.util.IdGenerator;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

@Service
@Slf4j
@RequiredArgsConstructor
@SuppressWarnings("null")
public class ChatAttachmentService {

    private static final int MAX_TEXT_CONTENT_CHARS = 16_000;
    private static final int MAX_IMAGE_BASE64_CHARS = 200_000;

    private final ChatSessionRepository chatSessionRepository;
    private final ChatThreadAttachmentRepository chatThreadAttachmentRepository;

    @Value("${chat.attachment.max-size-bytes:10485760}")
    private long maxSizeBytes;

    @Value("${chat.attachment.allowed-extensions:txt,md,pdf,doc,docx,csv,xlsx,png,jpg,jpeg}")
    private String allowedExtensionsConfig;

    @Value("${chat.attachment.storage-dir:uploads/chat/attachments}")
    private String attachmentStorageDir;

    @Transactional
    public AttachmentResponseDto uploadAttachment(String threadId, Integer userId, MultipartFile file) {
        ensureThreadOwner(threadId, userId);
        validateFile(file);

        String fileId = IdGenerator.uuid();
        String originalFileName = file.getOriginalFilename() != null ? file.getOriginalFilename() : "file";
        String ext = getExtension(originalFileName);

        try {
            Path baseDir = Paths.get(attachmentStorageDir).toAbsolutePath().normalize();
            Files.createDirectories(baseDir);

            Path target = baseDir.resolve(fileId + (ext.isBlank() ? "" : "." + ext));
            file.transferTo(target);

            ChatThreadAttachment attachment = new ChatThreadAttachment();
            attachment.setFileId(fileId);
            attachment.setThreadId(threadId);
            attachment.setUserId(userId);
            attachment.setFileName(originalFileName);
            attachment.setFileType(file.getContentType());
            attachment.setFileSize(file.getSize());
            attachment.setStatus("uploaded");
            attachment.setStoragePath(target.toString());
            attachment.setTruncated(false);

            ChatThreadAttachment saved = chatThreadAttachmentRepository.save(attachment);
            return toResponse(saved);
        } catch (Exception e) {
            log.error("Failed to upload attachment: threadId={}, userId={}, err={}", threadId, userId, e.getMessage(), e);
            throw new BusinessException(ErrorCode.SYSTEM_ERROR.getCode(), "Failed to upload attachment");
        }
    }

    public AttachmentListResponseDto listAttachments(String threadId, Integer userId) {
        ensureThreadOwner(threadId, userId);
        List<AttachmentResponseDto> attachments = chatThreadAttachmentRepository
            .findByThreadIdAndUserIdOrderByCreatedAtDesc(threadId, userId)
            .stream()
            .map(this::toResponse)
            .toList();

        return AttachmentListResponseDto.builder()
            .attachments(attachments)
            .limits(AttachmentLimitsDto.builder()
                .allowedExtensions(getAllowedExtensions())
                .maxSizeBytes(maxSizeBytes)
                .build())
            .build();
    }

    @Transactional
    public void deleteAttachment(String threadId, String fileId, Integer userId) {
        ensureThreadOwner(threadId, userId);

        ChatThreadAttachment attachment = chatThreadAttachmentRepository
            .findByThreadIdAndFileIdAndUserId(threadId, fileId, userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Attachment not found"));

        try {
            Files.deleteIfExists(Paths.get(attachment.getStoragePath()));
        } catch (Exception e) {
            log.warn("Failed to delete attachment file from storage: path={}, err={}", attachment.getStoragePath(), e.getMessage());
        }

        chatThreadAttachmentRepository.delete(attachment);
    }

    public List<Attachment> loadAgentAttachments(String threadId, Integer userId) {
        ensureThreadOwner(threadId, userId);

        return chatThreadAttachmentRepository
            .findByThreadIdAndUserIdOrderByCreatedAtAsc(threadId, userId)
            .stream()
            .map(this::toAgentAttachment)
            .collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
    }

    private void ensureThreadOwner(String threadId, Integer userId) {
        chatSessionRepository.findBySessionIdAndUserId(threadId, userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.SESSION_NOT_FOUND));
    }

    private void validateFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "File is required");
        }
        if (file.getSize() > maxSizeBytes) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "File size exceeds limit");
        }

        String ext = getExtension(file.getOriginalFilename());
        if (!ext.isBlank() && !getAllowedExtensions().contains(ext)) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "File extension is not allowed");
        }
    }

    private List<String> getAllowedExtensions() {
        return Arrays.stream(allowedExtensionsConfig.split(","))
            .map(String::trim)
            .map(String::toLowerCase)
            .filter(s -> !s.isBlank())
            .toList();
    }

    private String getExtension(String fileName) {
        if (fileName == null || fileName.isBlank() || !fileName.contains(".")) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf('.') + 1).toLowerCase();
    }

    private AttachmentResponseDto toResponse(ChatThreadAttachment attachment) {
        return AttachmentResponseDto.builder()
            .fileId(attachment.getFileId())
            .fileName(attachment.getFileName())
            .fileType(attachment.getFileType())
            .fileSize(attachment.getFileSize())
            .status(attachment.getStatus())
            .uploadedAt(attachment.getCreatedAt() != null ? attachment.getCreatedAt().toString() : null)
            .truncated(Boolean.TRUE.equals(attachment.getTruncated()))
            .build();
    }

    private Attachment toAgentAttachment(ChatThreadAttachment attachment) {
        String content = loadAttachmentContent(attachment);
        Long fileIdValue = null;
        if (attachment.getFileId() != null) {
            try {
                fileIdValue = Long.parseLong(attachment.getFileId());
            } catch (NumberFormatException ignored) {
            }
        }
        return Attachment.builder()
            .fileId(fileIdValue)
            .fileName(attachment.getFileName())
            .mimeType(attachment.getFileType())
            .content(content)
            .build();
    }

    private String loadAttachmentContent(ChatThreadAttachment attachment) {
        if (attachment == null || attachment.getStoragePath() == null || attachment.getStoragePath().isBlank()) {
            return "";
        }

        Path path = Paths.get(attachment.getStoragePath());
        if (!Files.exists(path) || !Files.isRegularFile(path)) {
            log.warn("Attachment file not found, skip content loading: {}", attachment.getStoragePath());
            return "";
        }

        try {
            byte[] bytes = Files.readAllBytes(path);
            String mimeType = attachment.getFileType() == null ? "" : attachment.getFileType().toLowerCase();
            if (mimeType.startsWith("image/")) {
                String encoded = Base64.getEncoder().encodeToString(bytes);
                if (encoded.length() > MAX_IMAGE_BASE64_CHARS) {
                    encoded = encoded.substring(0, MAX_IMAGE_BASE64_CHARS);
                    attachment.setTruncated(true);
                }
                String mime = attachment.getFileType() == null || attachment.getFileType().isBlank()
                    ? "image/*"
                    : attachment.getFileType();
                return "data:" + mime + ";base64," + encoded;
            }

            String text = new String(bytes, StandardCharsets.UTF_8);
            if (text.length() > MAX_TEXT_CONTENT_CHARS) {
                attachment.setTruncated(true);
                return text.substring(0, MAX_TEXT_CONTENT_CHARS);
            }
            return text;
        } catch (Exception e) {
            log.warn("Failed to load attachment content, fileId={}, err={}", attachment.getFileId(), e.getMessage());
            return "";
        }
    }
}
