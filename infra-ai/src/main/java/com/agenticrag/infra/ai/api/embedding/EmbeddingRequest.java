package com.agenticrag.infra.ai.api.embedding;

import com.agenticrag.infra.ai.model.AiRuntimeContext;

/**
 * 嵌入请求体，封装待向量化的文本及运行时上下文
 */
public record EmbeddingRequest(
        String text,
        AiRuntimeContext runtimeContext
) {
}
