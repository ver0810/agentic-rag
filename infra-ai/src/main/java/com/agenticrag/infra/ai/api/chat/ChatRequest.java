package com.agenticrag.infra.ai.api.chat;

import com.agenticrag.infra.ai.model.AiChatScene;
import com.agenticrag.infra.ai.model.AiRuntimeContext;

/**
 * 聊天请求体，封装场景、消息内容、运行时上下文、会话 ID 与用户 ID
 */
public record ChatRequest(
        AiChatScene scene,
        String message,
        AiRuntimeContext runtimeContext,
        String conversationId,
        String userId
) {
}
