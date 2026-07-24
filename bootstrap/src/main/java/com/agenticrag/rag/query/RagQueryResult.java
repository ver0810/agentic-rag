package com.agenticrag.rag.query;

import java.util.List;

/**
 * RAG 查询结果，包含最终答案、调用链 ID、改写后的查询及引用信息。
 */
public record RagQueryResult(
        String answer,
        String traceId,
        String rewrittenQuery,
        List<Citation> citations,
        List<RetrievedChunk> retrievedChunks
) {
    public record Citation(
            String chunkId,
            String docId,
            String docName,
            Integer chunkIndex,
            String headingPath,
            String segmentType,
            Integer headingLevel,
            float score,
            String snippet
    ) {}

    public record RetrievedChunk(
            String chunkId,
            String docId,
            String docName,
            Integer chunkIndex,
            String headingPath,
            String segmentType,
            Integer headingLevel,
            float score,
            String content
    ) {}
}
