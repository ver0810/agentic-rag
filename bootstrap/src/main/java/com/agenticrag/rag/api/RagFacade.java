package com.agenticrag.rag.api;

import com.agenticrag.chat.dto.ChatEvent;
import com.agenticrag.rag.query.RagQueryResult;
import reactor.core.publisher.Flux;

/**
 * RAG 门面接口，提供同步查询与流式流式查询的统一入口。
 */
public interface RagFacade {

    RagQueryResult query(RagQueryRequest request);

    Flux<ChatEvent> streamQuery(RagQueryRequest request);
}
