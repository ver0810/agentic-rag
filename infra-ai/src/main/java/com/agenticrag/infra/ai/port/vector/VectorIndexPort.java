package com.agenticrag.infra.ai.port.vector;

import java.util.List;
import java.util.Map;

/**
 * 向量索引端口，定义向量存储、向量检索、关键词检索与删除的接口规范
 */
public interface VectorIndexPort {

    void store(String chunkId, String content, float[] embedding, Map<String, Object> metadata);

    List<? extends SearchResult> search(float[] queryEmbedding, int topK);

    List<? extends SearchResult> search(float[] queryEmbedding, int topK, Map<String, Object> filter);

    List<? extends SearchResult> keywordSearch(String query, int topK, Map<String, Object> filter);

    void deleteByDocId(String docId);

    void deleteByKbId(String kbId);

    interface SearchResult {
        String chunkId();

        String content();

        float score();

        Map<String, Object> metadata();
    }
}
