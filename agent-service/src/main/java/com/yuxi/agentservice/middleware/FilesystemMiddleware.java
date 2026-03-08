package com.yuxi.agentservice.middleware;

import java.util.Locale;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.yuxi.agentservice.state.Attachment;
import com.yuxi.agentservice.state.ChatbotState;

@Component
@Order(12)
public class FilesystemMiddleware implements AgentMiddleware {

    private static final String METADATA_FILESYSTEM_SYNCED = "attachments_filesystem_synced";

    @Override
    public void beforeModelCall(ChatbotState state) {
        if (state == null || state.getAttachments() == null || state.getAttachments().isEmpty()) {
            return;
        }
        if (Boolean.TRUE.equals(state.getMetadata().get(METADATA_FILESYSTEM_SYNCED))) {
            return;
        }

        for (Attachment attachment : state.getAttachments()) {
            if (attachment == null || attachment.getFileName() == null || attachment.getFileName().isBlank()) {
                continue;
            }
            String filePath = "/attachments/" + sanitizeFileName(attachment.getFileName());
            String content = attachment.getContent() == null ? "" : attachment.getContent();
            if (state.getFile(filePath) == null) {
                state.addFile(filePath, content);
            }
        }

        state.getMetadata().put(METADATA_FILESYSTEM_SYNCED, true);
    }

    private String sanitizeFileName(String fileName) {
        String normalized = fileName.trim().replace('\\', '_').replace('/', '_');
        if (normalized.isBlank()) {
            return "attachment.txt";
        }
        return normalized.toLowerCase(Locale.ROOT);
    }
}