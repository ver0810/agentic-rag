package com.agenticrag.infra.ai.service;

import com.agenticrag.infra.ai.model.AiChatScene;
import com.agenticrag.infra.ai.model.AiRuntimeContext;
import reactor.core.publisher.Flux;

/**
 * AI 聊天服务接口，定义同步调用与流式调用的服务契约
 */
public interface AiChatService {

    String call(AiChatScene scene, String message, AiRuntimeContext context, String conversationId, String userId);

    Flux<String> stream(AiChatScene scene, String message, AiRuntimeContext context, String conversationId, String userId);
}
