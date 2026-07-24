package com.agenticrag.infra.ai.api.embedding;

/**
 * AI 嵌入门面接口，提供文本向量化能力
 */
public interface AiEmbeddingFacade {

    EmbeddingResponse embed(EmbeddingRequest request);
}
