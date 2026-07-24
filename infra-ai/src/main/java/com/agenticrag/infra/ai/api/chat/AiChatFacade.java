package com.agenticrag.infra.ai.api.chat;

import reactor.core.publisher.Flux;

/**
 * AI 聊天门面接口，定义同步聊天与流式聊天能力
 */
public interface AiChatFacade {

    ChatResponse chat(ChatRequest request);

    Flux<String> stream(ChatRequest request);
}
