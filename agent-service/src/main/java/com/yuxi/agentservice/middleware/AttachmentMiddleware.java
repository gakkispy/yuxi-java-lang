package com.yuxi.agentservice.middleware;

import java.util.List;

import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import com.yuxi.agentservice.state.Attachment;
import com.yuxi.agentservice.state.ChatbotState;

import dev.langchain4j.data.message.SystemMessage;

@Component
@Order(13)
public class AttachmentMiddleware implements AgentMiddleware {

    private static final String METADATA_ATTACHMENTS_PROMPT_INJECTED = "attachments_prompt_injected";
    private static final int MAX_INLINE_CONTENT_CHARS = 4_000;

    @Override
    public void beforeModelCall(ChatbotState state) {
        if (state == null || state.getAttachments() == null || state.getAttachments().isEmpty()) {
            return;
        }
        if (Boolean.TRUE.equals(state.getMetadata().get(METADATA_ATTACHMENTS_PROMPT_INJECTED))) {
            return;
        }

        String prompt = buildAttachmentPrompt(state.getAttachments());
        if (prompt.isBlank()) {
            return;
        }

        state.getMessages().add(0, SystemMessage.from(prompt));
        state.getMetadata().put(METADATA_ATTACHMENTS_PROMPT_INJECTED, true);
    }

    private String buildAttachmentPrompt(List<Attachment> attachments) {
        StringBuilder builder = new StringBuilder();
        builder.append("以下是用户上传的附件内容，请在回答中结合这些信息：\n");

        int index = 1;
        for (Attachment attachment : attachments) {
            if (attachment == null) {
                continue;
            }

            String name = attachment.getFileName() == null || attachment.getFileName().isBlank()
                ? "attachment-" + index
                : attachment.getFileName();
            String mimeType = attachment.getMimeType() == null ? "unknown" : attachment.getMimeType();
            String content = attachment.getContent() == null ? "" : attachment.getContent();

            builder.append("\n[").append(index).append("] ").append(name)
                .append(" (mime=").append(mimeType).append(")\n");

            if (content.isBlank()) {
                builder.append("(无可读内容)\n");
            } else if (content.startsWith("data:image/")) {
                builder.append("(图片附件，已提供 base64 data URL，长度=")
                    .append(content.length()).append(")\n");
            } else {
                String inline = content.length() > MAX_INLINE_CONTENT_CHARS
                    ? content.substring(0, MAX_INLINE_CONTENT_CHARS)
                    : content;
                builder.append(inline);
                if (content.length() > MAX_INLINE_CONTENT_CHARS) {
                    builder.append("\n...(content truncated)");
                }
                builder.append("\n");
            }
            index++;
        }

        return builder.toString();
    }
}