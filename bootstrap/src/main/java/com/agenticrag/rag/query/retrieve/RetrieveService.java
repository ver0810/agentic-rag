package com.agenticrag.rag.query.retrieve;

import java.util.List;

/**
 * 检索服务接口，负责根据一组查询从向量索引中召回相关 chunk。
 */
public interface RetrieveService {

    /**
     * 执行检索。
     *
     * @param queries   查询列表（可能已经过改写或多查询扩展）
     * @param kbId      知识库 ID，用于 metadata 过滤
     * @param topK      每个查询召回的最大数量
     * @param threshold 相似度阈值
     * @param traceId   链路追踪 ID
     * @return 检索结果
     */
    RetrieveResult retrieve(List<String> queries, String kbId, int topK, double threshold, String traceId);
}
