package com.yuxi.agentservice.service;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;

import com.knuddels.jtokkit.Encodings;
import com.knuddels.jtokkit.api.Encoding;
import com.knuddels.jtokkit.api.EncodingRegistry;
import com.knuddels.jtokkit.api.EncodingType;
import com.knuddels.jtokkit.api.ModelType;

import dev.langchain4j.data.message.AiMessage;
import dev.langchain4j.data.message.ChatMessage;
import dev.langchain4j.data.message.SystemMessage;
import dev.langchain4j.data.message.ToolExecutionResultMessage;
import dev.langchain4j.data.message.UserMessage;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class TokenCountService {

    private final EncodingRegistry encodingRegistry = Encodings.newLazyEncodingRegistry();

    public int countTokens(List<ChatMessage> messages, String model) {
        if (messages == null || messages.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (ChatMessage message : messages) {
            total += countTokens(extractText(message), model);
            total += 4;
        }
        return total;
    }

    public int countTokens(String text, String model) {
        if (text == null || text.isBlank()) {
            return 0;
        }
        Encoding encoding = resolveEncoding(model);
        return encoding.countTokens(text);
    }

    private Encoding resolveEncoding(String model) {
        ModelType modelType = resolveModelType(model);
        if (modelType != null) {
            try {
                return encodingRegistry.getEncodingForModel(modelType);
            } catch (Exception ex) {
                log.debug("Failed to resolve model-specific encoding for {}: {}", model, ex.getMessage());
            }
        }
        return encodingRegistry.getEncoding(EncodingType.CL100K_BASE);
    }

    private ModelType resolveModelType(String model) {
        if (model == null || model.isBlank()) {
            return null;
        }
        String normalized = model.trim().replace('-', '_').toUpperCase(Locale.ROOT);
        try {
            return ModelType.valueOf(normalized);
        } catch (IllegalArgumentException ignored) {
            if (model.startsWith("gpt-4")) {
                return ModelType.GPT_4;
            }
            if (model.startsWith("gpt-3.5")) {
                return ModelType.GPT_3_5_TURBO;
            }
            return null;
        }
    }

    private String extractText(ChatMessage message) {
        if (message == null) {
            return "";
        }
        if (message instanceof UserMessage userMessage) {
            return userMessage.singleText();
        }
        if (message instanceof SystemMessage systemMessage) {
            return systemMessage.text();
        }
        if (message instanceof AiMessage aiMessage) {
            String text = aiMessage.text();
            return text == null ? "" : text;
        }
        if (message instanceof ToolExecutionResultMessage toolMessage) {
            return toolMessage.text();
        }
        return message.toString();
    }
}
