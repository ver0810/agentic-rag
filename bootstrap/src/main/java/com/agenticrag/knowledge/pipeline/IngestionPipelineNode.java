package com.agenticrag.knowledge.pipeline;

/**
 * 文档摄取流水线节点接口，每个节点负责单一处理阶段。
 */
public interface IngestionPipelineNode {

    String name();

    void execute(IngestionPipelineContext context);
}
