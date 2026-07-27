package com.agenticrag.knowledge.pipeline;

import com.agenticrag.knowledge.dao.entity.KnowledgeChunkEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeDocumentChunkLogEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeDocumentEntity;
import com.agenticrag.knowledge.service.ChunkResult;
import com.agenticrag.rag.parser.StructuredParseResult;
import lombok.Data;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 文档摄取流水线上下文，承载各节点之间的状态与中间结果。
 */
@Data
public class IngestionPipelineContext {

    private final String docId;
    private String taskId;
    private KnowledgeDocumentEntity document;
    private KnowledgeDocumentChunkLogEntity processLog;
    private StructuredParseResult parseResult;
    private List<ChunkResult> chunkResults;
    private List<float[]> embeddings;
    private List<KnowledgeChunkEntity> savedChunks = new ArrayList<>();
    private Exception failure;
    private final Map<String, Long> nodeDurations = new LinkedHashMap<>();

    public IngestionPipelineContext(String docId) {
        this.docId = docId;
    }

    public IngestionPipelineContext(String docId, String taskId) {
        this.docId = docId;
        this.taskId = taskId;
    }
}
