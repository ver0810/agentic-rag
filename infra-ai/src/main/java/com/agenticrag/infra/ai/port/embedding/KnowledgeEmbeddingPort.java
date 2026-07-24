package com.agenticrag.infra.ai.port.embedding;

import java.util.List;

/**
 * 知识库嵌入端口，定义文本向量化及批量向量化的接口规范
 */
public interface KnowledgeEmbeddingPort {

    float[] embed(String text);

    List<float[]> embedAll(List<String> texts);
}
