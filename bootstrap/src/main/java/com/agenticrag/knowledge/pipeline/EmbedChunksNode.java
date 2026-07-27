package com.agenticrag.knowledge.pipeline;

import com.agenticrag.infra.ai.port.embedding.KnowledgeEmbeddingPort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 流水线节点：为分块结果生成向量嵌入。
 */
@Slf4j
@Component
@Order(4)
public class EmbedChunksNode implements IngestionPipelineNode {

    private final KnowledgeEmbeddingPort knowledgeEmbeddingPort;

    public EmbedChunksNode(KnowledgeEmbeddingPort knowledgeEmbeddingPort) {
        this.knowledgeEmbeddingPort = knowledgeEmbeddingPort;
    }

    @Override
    public String name() {
        return "embed";
    }

    @Override
    public void execute(IngestionPipelineContext context) {
        List<String> chunks = context.getChunkResults().stream()
                .map(com.agenticrag.knowledge.service.ChunkResult::content)
                .toList();
        List<float[]> embeddings = knowledgeEmbeddingPort.embedAll(new ArrayList<>(chunks));
        context.setEmbeddings(embeddings);
        log.info("Embeddings generated: docId={}, embeddings={}", context.getDocument().getId(), embeddings.size());
    }
}
