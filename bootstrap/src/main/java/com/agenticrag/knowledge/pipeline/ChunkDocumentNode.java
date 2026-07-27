package com.agenticrag.knowledge.pipeline;

import com.agenticrag.common.ApiException;
import com.agenticrag.knowledge.service.ChunkResult;
import com.agenticrag.knowledge.service.DocumentChunkingService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 流水线节点：将解析结果分块。
 */
@Slf4j
@Component
@Order(3)
public class ChunkDocumentNode implements IngestionPipelineNode {

    private final DocumentChunkingService documentChunkingService;

    public ChunkDocumentNode(DocumentChunkingService documentChunkingService) {
        this.documentChunkingService = documentChunkingService;
    }

    @Override
    public String name() {
        return "chunk";
    }

    @Override
    public void execute(IngestionPipelineContext context) {
        var doc = context.getDocument();
        List<ChunkResult> chunkResults = documentChunkingService.chunkWithMetadata(
                context.getParseResult(), doc.getChunkStrategy(), doc.getChunkConfig());
        if (chunkResults.isEmpty()) {
            throw ApiException.badRequest("document_no_content", "Document did not produce any chunks");
        }
        context.setChunkResults(chunkResults);
        log.info("Document chunked: docId={}, chunks={}", doc.getId(), chunkResults.size());
    }
}
