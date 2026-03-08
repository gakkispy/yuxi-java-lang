package com.yuxi.agentservice.middleware;

/**
 * Shared metadata keys between runtime middleware and orchestrator.
 */
public final class RuntimeMetadataKeys {

    private RuntimeMetadataKeys() {
    }

    public static final String LLM_PROVIDER = "llm_provider";
    public static final String LLM_MODEL = "llm_model";
    public static final String SYSTEM_PROMPT = "system_prompt";
    public static final String ENABLED_TOOLS = "enabled_tools";
    public static final String ENABLED_MCPS = "enabled_mcps";

    public static final String RUNTIME_LLM_PROVIDER = "runtime_llm_provider";
    public static final String RUNTIME_LLM_MODEL = "runtime_llm_model";
    public static final String RUNTIME_SYSTEM_PROMPT = "runtime_system_prompt";
    public static final String RUNTIME_ENABLED_TOOLS = "runtime_enabled_tools";
    public static final String RUNTIME_ENABLED_MCPS = "runtime_enabled_mcps";
}
