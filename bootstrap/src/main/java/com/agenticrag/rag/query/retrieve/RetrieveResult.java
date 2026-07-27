package com.agenticrag.rag.query.retrieve;

import com.agenticrag.infra.ai.port.vector.VectorIndexPort;

import java.util.List;

/**
 * 检索结果，包含候选 chunk、embedding token 与成本估算。
 */
public record RetrieveResult(
        List<? extends VectorIndexPort.SearchResult> results,
        int totalEstimatedEmbeddingTokens,
        double totalEstimatedEmbeddingCost
) {
}
