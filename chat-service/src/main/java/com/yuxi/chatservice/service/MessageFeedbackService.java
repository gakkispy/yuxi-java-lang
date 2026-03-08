package com.yuxi.chatservice.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.yuxi.chatservice.dto.MessageFeedbackRequestDto;
import com.yuxi.chatservice.dto.MessageFeedbackResponseDto;
import com.yuxi.chatservice.entity.ChatMessage;
import com.yuxi.chatservice.entity.ChatMessageFeedback;
import com.yuxi.chatservice.repository.ChatMessageFeedbackRepository;
import com.yuxi.chatservice.repository.ChatMessageRepository;
import com.yuxi.chatservice.repository.ChatSessionRepository;
import com.yuxi.common.exception.BusinessException;
import com.yuxi.common.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
@SuppressWarnings("null")
public class MessageFeedbackService {

    private final ChatMessageRepository chatMessageRepository;
    private final ChatSessionRepository chatSessionRepository;
    private final ChatMessageFeedbackRepository chatMessageFeedbackRepository;

    @Transactional
    public MessageFeedbackResponseDto submitFeedback(String messageId, Integer userId, MessageFeedbackRequestDto request) {
        validateRating(request.getRating());

        ChatMessage message = ensureMessageAccessible(messageId, userId);

        ChatMessageFeedback feedback = chatMessageFeedbackRepository
            .findByMessageIdAndUserId(messageId, userId)
            .orElseGet(ChatMessageFeedback::new);

        feedback.setMessageId(message.getMessageId());
        feedback.setUserId(userId);
        feedback.setRating(request.getRating().toLowerCase());
        feedback.setReason(request.getReason());

        ChatMessageFeedback saved = chatMessageFeedbackRepository.save(feedback);
        return toResponse(saved);
    }

    public MessageFeedbackResponseDto getFeedback(String messageId, Integer userId) {
        ensureMessageAccessible(messageId, userId);

        ChatMessageFeedback feedback = chatMessageFeedbackRepository
            .findByMessageIdAndUserId(messageId, userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Feedback not found"));

        return toResponse(feedback);
    }

    private ChatMessage ensureMessageAccessible(String messageId, Integer userId) {
        ChatMessage message = chatMessageRepository.findById(messageId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Message not found"));

        chatSessionRepository.findBySessionIdAndUserId(message.getSessionId(), userId)
            .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "Message not found"));

        return message;
    }

    private void validateRating(String rating) {
        if (rating == null || rating.isBlank()) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "rating is required");
        }
        String normalized = rating.toLowerCase();
        if (!"like".equals(normalized) && !"dislike".equals(normalized)) {
            throw new BusinessException(ErrorCode.INVALID_PARAMS, "rating must be like or dislike");
        }
    }

    private MessageFeedbackResponseDto toResponse(ChatMessageFeedback feedback) {
        return MessageFeedbackResponseDto.builder()
            .id(feedback.getId())
            .messageId(feedback.getMessageId())
            .rating(feedback.getRating())
            .reason(feedback.getReason())
            .createdAt(feedback.getCreatedAt() != null ? feedback.getCreatedAt().toString() : null)
            .build();
    }
}
