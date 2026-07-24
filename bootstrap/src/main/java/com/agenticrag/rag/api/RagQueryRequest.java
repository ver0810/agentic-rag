package com.agenticrag.rag.api;

import com.agenticrag.infra.ai.model.AiRuntimeContext;

/**
 * RAG 查询请求，包含用户查询、知识库 ID、用户信息、运行时上下文及分页参数。
 */
public record RagQueryRequest(
        String query,
        String knowledgeBaseId,
        String userId,
        AiRuntimeContext runtimeContext,
        Integer topK,
        String conversationId
) {}
