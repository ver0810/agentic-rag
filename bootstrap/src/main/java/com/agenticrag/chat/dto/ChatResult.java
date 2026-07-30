package com.agenticrag.chat.dto;

import com.agenticrag.rag.query.RagQueryResult;

import java.util.List;

public record ChatResult(
        String answer,
        String sourceType,
        String scene,
        String kbId,
        String traceId,
        String rewrittenQuery,
        List<RagQueryResult.Citation> citations,
        List<RagQueryResult.RetrievedChunk> retrievedChunks,
        Object verification,
        String conversationId
) {
    public ChatResult(String answer, String sourceType, String scene, String kbId, String traceId, String rewrittenQuery, List<RagQueryResult.Citation> citations, List<RagQueryResult.RetrievedChunk> retrievedChunks) {
        this(answer, sourceType, scene, kbId, traceId, rewrittenQuery, citations, retrievedChunks, null, null);
    }

    public ChatResult withConversationId(String conversationId) {
        return new ChatResult(answer, sourceType, scene, kbId, traceId, rewrittenQuery, citations, retrievedChunks, verification, conversationId);
    }
}
