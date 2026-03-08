package com.yuxi.agentservice.state;

/**
 * @deprecated 请直接使用 LangChain4j 原生工具类型替代：
 * <ul>
 *   <li>工具调用入参 → {@link dev.langchain4j.agent.tool.ToolExecutionRequest}
 *       （由 {@link dev.langchain4j.data.message.AiMessage#toolExecutionRequests()} 返回）</li>
 *   <li>工具执行结果 → {@link dev.langchain4j.data.message.ToolExecutionResultMessage}</li>
 * </ul>
 * 无需单独维护 ToolCallRecord 列表，工具调用信息已原生保存在消息流中。
 */
@Deprecated
public final class ToolCallRecord {
    private ToolCallRecord() {}
}
