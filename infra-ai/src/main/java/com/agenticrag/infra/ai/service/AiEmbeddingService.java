package com.agenticrag.infra.ai.service;

import com.agenticrag.infra.ai.model.AiRuntimeContext;
import java.util.List;

/**
 * AI 嵌入服务接口，定义文本向量化及批量向量化的服务契约
 */
public interface AiEmbeddingService {

    float[] embed(String text);

    float[] embed(String text, AiRuntimeContext context);

    List<float[]> embedAll(List<String> texts);

    List<float[]> embedAll(List<String> texts, AiRuntimeContext context);
}
