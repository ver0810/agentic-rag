package com.agenticrag.infra.ai.api.embedding;

/**
 * 嵌入响应体，包含文本对应的向量
 */
public record EmbeddingResponse(float[] vector) {
}
