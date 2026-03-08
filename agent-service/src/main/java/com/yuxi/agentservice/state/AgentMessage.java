package com.yuxi.agentservice.state;

/**
 * @deprecated 请直接使用 LangChain4j 原生消息类型替代：
 * <ul>
 *   <li>role="user"      → {@link dev.langchain4j.data.message.UserMessage#from(String)}</li>
 *   <li>role="assistant" → {@link dev.langchain4j.data.message.AiMessage#from(String)}</li>
 *   <li>role="system"    → {@link dev.langchain4j.data.message.SystemMessage#from(String)}</li>
 *   <li>role="tool"      → {@link dev.langchain4j.data.message.ToolExecutionResultMessage}</li>
 * </ul>
 * 统一用 {@link dev.langchain4j.data.message.ChatMessage} 作为消息集合的泛型类型。
 */
@Deprecated
public final class AgentMessage {
    private AgentMessage() {}
}
