package com.agenticrag.knowledge.pipeline;

import com.agenticrag.common.ApiException;
import com.agenticrag.knowledge.dao.entity.KnowledgeDocumentChunkLogEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeDocumentEntity;
import com.agenticrag.knowledge.dao.mapper.KnowledgeDocumentChunkLogMapper;
import com.agenticrag.knowledge.dao.mapper.KnowledgeDocumentMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 流水线节点：加载文档并初始化处理日志，将文档状态置为 running。
 */
@Slf4j
@Component
@Order(1)
public class LoadDocumentNode implements IngestionPipelineNode {

    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final KnowledgeDocumentChunkLogMapper knowledgeDocumentChunkLogMapper;

    public LoadDocumentNode(KnowledgeDocumentMapper knowledgeDocumentMapper,
                            KnowledgeDocumentChunkLogMapper knowledgeDocumentChunkLogMapper) {
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.knowledgeDocumentChunkLogMapper = knowledgeDocumentChunkLogMapper;
    }

    @Override
    public String name() {
        return "load";
    }

    @Override
    public void execute(IngestionPipelineContext context) {
        String docId = context.getDocId();
        KnowledgeDocumentEntity doc = knowledgeDocumentMapper.selectById(docId);
        if (doc == null) {
            throw ApiException.notFound("knowledge_document_not_found", "Document not found: " + docId);
        }

        doc.setStatus("running");
        doc.setUpdateTime(LocalDateTime.now());
        knowledgeDocumentMapper.updateById(doc);
        context.setDocument(doc);

        KnowledgeDocumentChunkLogEntity processLog = new KnowledgeDocumentChunkLogEntity();
        processLog.setDocId(docId);
        processLog.setStatus("running");
        processLog.setProcessMode(doc.getProcessMode());
        processLog.setChunkStrategy(doc.getChunkStrategy());
        processLog.setPipelineId(doc.getPipelineId());
        processLog.setStartTime(LocalDateTime.now());
        processLog.setCreateTime(LocalDateTime.now());
        processLog.setUpdateTime(LocalDateTime.now());
        knowledgeDocumentChunkLogMapper.insert(processLog);
        context.setProcessLog(processLog);

        log.info("Document loaded for ingestion: docId={}, fileUrl={}, fileType={}",
                docId, doc.getFileUrl(), doc.getFileType());
    }
}
