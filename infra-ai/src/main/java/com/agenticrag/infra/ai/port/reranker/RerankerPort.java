package com.agenticrag.infra.ai.port.reranker;

import java.util.List;
import java.util.Map;

/**
 * 重排序端口，定义候选文档重排序的接口规范
 */
public interface RerankerPort {

    List<RerankResult> rerank(String query, List<RerankCandidate> candidates, int topK);

    record RerankCandidate(
            String chunkId,
            String content,
            float originalScore,
            Map<String, Object> metadata
    ) {}

    record RerankResult(
            String chunkId,
            String content,
            float score,
            Map<String, Object> metadata
    ) {}
}
