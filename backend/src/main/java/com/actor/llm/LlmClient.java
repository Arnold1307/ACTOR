package com.actor.llm;

import com.actor.integration.mcp.McpToolDefinition;

import java.util.List;
import java.util.function.Consumer;

public interface LlmClient {
    String chat(String apiKey, String model, String systemPrompt, String userMessage);

    // Streams tokens via onToken; falls back to single-chunk if not overridden.
    default void chatStream(String apiKey, String model, String systemPrompt, String userMessage,
                            Consumer<String> onToken) {
        onToken.accept(chat(apiKey, model, systemPrompt, userMessage));
    }

    /**
     * Chat with tool use support. When the LLM emits a tool_use block, calls toolExecutor
     * with (toolName, inputJson) and feeds the result back. Loops up to maxRounds times.
     * Falls back to plain chat() if tools is empty.
     */
    @FunctionalInterface
    interface ToolCallExecutor {
        String execute(String toolName, String inputJson);
    }

    default String chatWithTools(String apiKey, String model, String systemPrompt,
                                  String userMessage, List<McpToolDefinition> tools,
                                  ToolCallExecutor executor) {
        return chat(apiKey, model, systemPrompt, userMessage);
    }
}
