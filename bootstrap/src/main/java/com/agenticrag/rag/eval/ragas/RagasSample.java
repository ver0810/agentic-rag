package com.agenticrag.rag.eval.ragas;

/**
 * RAGAS 评测样本，包含问题 ID、问题文本和标准答案。
 */
public record RagasSample(
        String id,
        String question,
        String groundTruth
) {
}
