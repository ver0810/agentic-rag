package com.agenticrag.knowledge.service.impl;

import com.agenticrag.common.ApiException;
import com.agenticrag.framework.infrastructure.mq.EventPublisherPort;
import com.agenticrag.knowledge.dao.entity.KnowledgeBaseEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeChunkEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeDocumentEntity;
import com.agenticrag.knowledge.dao.mapper.KnowledgeBaseMapper;
import com.agenticrag.knowledge.dao.mapper.KnowledgeChunkMapper;
import com.agenticrag.knowledge.dao.mapper.KnowledgeDocumentMapper;
import com.agenticrag.knowledge.dto.DocumentChunkPreviewDTO;
import com.agenticrag.knowledge.dto.DocumentStructurePreviewDTO;
import com.agenticrag.knowledge.pipeline.IngestionPipelineExecutor;
import com.agenticrag.knowledge.service.ChunkResult;
import com.agenticrag.knowledge.service.DocumentChunkingService;
import com.agenticrag.knowledge.service.IngestionTaskService;
import com.agenticrag.knowledge.service.KnowledgeBaseService;
import com.agenticrag.common.SessionIdGenerator;
import com.agenticrag.infra.ai.port.storage.DocumentStoragePort;
import com.agenticrag.infra.ai.port.vector.VectorIndexPort;
import com.agenticrag.rag.parser.DocumentParserFactory;
import com.agenticrag.rag.parser.StructuredParseResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.util.StringUtils;

import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 知识库服务实现，提供知识库/文档的 CRUD、文件上传、文档解析分块嵌入的完整处理流水线。
 */
@Slf4j
@Service
public class KnowledgeBaseServiceImpl implements KnowledgeBaseService {

    private static final int DEFAULT_PREVIEW_MAX_SEGMENTS = 80;
    private static final int DEFAULT_PREVIEW_MAX_PAGES = 10;
    private static final int DEFAULT_PREVIEW_MAX_CHUNKS = 20;
    private static final int MAX_PREVIEW_CONTENT_CHARS = 600;

    private final KnowledgeBaseMapper knowledgeBaseMapper;
    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final KnowledgeChunkMapper knowledgeChunkMapper;
    private final DocumentStoragePort documentStoragePort;
    private final DocumentParserFactory documentParserFactory;
    private final VectorIndexPort vectorIndexPort;
    private final DocumentChunkingService documentChunkingService;
    private final IngestionTaskService ingestionTaskService;
    private final EventPublisherPort eventPublisher;
    private final IngestionPipelineExecutor pipelineExecutor;

    public KnowledgeBaseServiceImpl(KnowledgeBaseMapper knowledgeBaseMapper,
                                    KnowledgeDocumentMapper knowledgeDocumentMapper,
                                    KnowledgeChunkMapper knowledgeChunkMapper,
                                    DocumentStoragePort documentStoragePort,
                                    DocumentParserFactory documentParserFactory,
                                    VectorIndexPort vectorIndexPort,
                                    DocumentChunkingService documentChunkingService,
                                    IngestionTaskService ingestionTaskService,
                                    EventPublisherPort eventPublisher,
                                    IngestionPipelineExecutor pipelineExecutor) {
        this.knowledgeBaseMapper = knowledgeBaseMapper;
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.knowledgeChunkMapper = knowledgeChunkMapper;
        this.documentStoragePort = documentStoragePort;
        this.documentParserFactory = documentParserFactory;
        this.vectorIndexPort = vectorIndexPort;
        this.documentChunkingService = documentChunkingService;
        this.ingestionTaskService = ingestionTaskService;
        this.eventPublisher = eventPublisher;
        this.pipelineExecutor = pipelineExecutor;
    }

    @Override
    @Transactional
    public KnowledgeBaseEntity create(KnowledgeBaseEntity knowledgeBase) {
        knowledgeBase.setCreateTime(LocalDateTime.now());
        knowledgeBase.setUpdateTime(LocalDateTime.now());
        knowledgeBase.setDeleted(0);
        knowledgeBaseMapper.insert(knowledgeBase);
        return knowledgeBase;
    }

    @Override
    public KnowledgeBaseEntity getById(String id, String userId) {
        return requireKnowledgeBase(id, userId);
    }

    @Override
    public List<KnowledgeBaseEntity> list(String userId) {
        return knowledgeBaseMapper.selectList(
                new LambdaQueryWrapper<KnowledgeBaseEntity>()
                        .eq(KnowledgeBaseEntity::getCreatedBy, userId)
                        .eq(KnowledgeBaseEntity::getDeleted, 0)
                        .orderByDesc(KnowledgeBaseEntity::getCreateTime));
    }

    @Override
    @Transactional
    public void delete(String id, String userId) {
        KnowledgeBaseEntity kb = requireKnowledgeBase(id, userId);
        kb.setDeleted(1);
        kb.setUpdateTime(LocalDateTime.now());
        knowledgeBaseMapper.updateById(kb);

        knowledgeDocumentMapper.update(
                null,
                new LambdaUpdateWrapper<KnowledgeDocumentEntity>()
                        .eq(KnowledgeDocumentEntity::getKbId, id)
                        .set(KnowledgeDocumentEntity::getDeleted, 1));
        knowledgeChunkMapper.delete(
                new LambdaQueryWrapper<KnowledgeChunkEntity>()
                        .eq(KnowledgeChunkEntity::getKbId, id));
        vectorIndexPort.deleteByKbId(id);
    }

    @Override
    @Transactional
    public KnowledgeDocumentEntity uploadDocument(String kbId, String fileName, String fileType, long fileSize, String fileUrl, String userId) {
        requireKnowledgeBase(kbId, userId);
        KnowledgeDocumentEntity document = new KnowledgeDocumentEntity();
        document.setKbId(kbId);
        document.setDocName(fileName);
        document.setFileType(fileType);
        document.setFileSize(fileSize);
        document.setFileUrl(fileUrl);
        document.setEnabled(1);
        document.setStatus("pending");
        document.setProcessMode("chunk");
        document.setChunkStrategy("paragraph");
        document.setChunkConfig(null);
        document.setChunkCount(0);
        document.setCreatedBy(userId);
        document.setCreateTime(LocalDateTime.now());
        document.setUpdateTime(LocalDateTime.now());
        document.setDeleted(0);
        knowledgeDocumentMapper.insert(document);
        return document;
    }

    @Override
    public List<KnowledgeDocumentEntity> listDocuments(String kbId, String userId) {
        requireKnowledgeBase(kbId, userId);
        return knowledgeDocumentMapper.selectList(
                new LambdaQueryWrapper<KnowledgeDocumentEntity>()
                        .eq(KnowledgeDocumentEntity::getKbId, kbId)
                        .eq(KnowledgeDocumentEntity::getCreatedBy, userId)
                        .eq(KnowledgeDocumentEntity::getDeleted, 0)
                        .orderByDesc(KnowledgeDocumentEntity::getCreateTime));
    }

    @Override
    @Transactional
    public void deleteDocument(String docId, String userId) {
        KnowledgeDocumentEntity doc = requireDocument(docId, userId);
        doc.setDeleted(1);
        doc.setUpdateTime(LocalDateTime.now());
        knowledgeDocumentMapper.updateById(doc);

        knowledgeChunkMapper.delete(
                new LambdaQueryWrapper<KnowledgeChunkEntity>()
                        .eq(KnowledgeChunkEntity::getDocId, docId));
        vectorIndexPort.deleteByDocId(docId);
        documentStoragePort.delete(doc.getFileUrl());
    }

    @Override
    @Transactional
    public String enqueueProcessDocument(String docId, String userId) {
        KnowledgeDocumentEntity doc = requireDocument(docId, userId);
        String status = normalizeStatus(doc.getStatus());
        if ("queued".equals(status) || "running".equals(status)) {
            throw ApiException.badRequest("document_processing_in_progress", "文档正在处理中，请稍后再试");
        }
        doc.setStatus("queued");
        doc.setUpdateTime(LocalDateTime.now());
        knowledgeDocumentMapper.updateById(doc);
        String taskId = ingestionTaskService.enqueueDocumentTask(doc, userId);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                eventPublisher.publishIngestionEvent(docId, taskId, userId);
            }
        });
        return taskId;
    }

    @Override
    @Transactional
    public void processDocument(String docId) {
        pipelineExecutor.run(docId);
    }

    @Override
    public Integer getDocumentChunkCount(String docId) {
        KnowledgeDocumentEntity doc = knowledgeDocumentMapper.selectById(docId);
        return doc == null ? 0 : doc.getChunkCount();
    }

    @Override
    public DocumentStructurePreviewDTO previewDocumentStructure(String docId,
                                                                String userId,
                                                                String strategy,
                                                                Integer maxSegments,
                                                                Integer maxPages,
                                                                Integer maxChunks) {
        KnowledgeDocumentEntity doc = requireDocument(docId, userId);
        String effectiveStrategy = StringUtils.hasText(strategy) ? strategy.trim() : doc.getChunkStrategy();
        if (!StringUtils.hasText(effectiveStrategy)) {
            effectiveStrategy = "paragraph";
        }

        StructuredParseResult parseResult;
        try (InputStream fileStream = documentStoragePort.load(doc.getFileUrl())) {
            var parser = documentParserFactory.getParser(doc.getFileType(), effectiveStrategy);
            parseResult = parser.parseStructured(fileStream, doc.getFileType(), effectiveStrategy);
        } catch (Exception e) {
            throw new RuntimeException("Document structure preview failed: " + e.getMessage(), e);
        }

        List<ChunkResult> chunkResults = documentChunkingService.chunkWithMetadata(
                parseResult,
                effectiveStrategy,
                doc.getChunkConfig());

        int safeMaxSegments = sanitizePreviewSize(maxSegments, DEFAULT_PREVIEW_MAX_SEGMENTS, 200);
        int safeMaxPages = sanitizePreviewSize(maxPages, DEFAULT_PREVIEW_MAX_PAGES, 50);
        int safeMaxChunks = sanitizePreviewSize(maxChunks, DEFAULT_PREVIEW_MAX_CHUNKS, 100);

        Map<String, Object> metadata = new LinkedHashMap<>(parseResult.documentMetadata() == null ? Map.of() : parseResult.documentMetadata());
        metadata.put("previewTotalSegments", parseResult.segments().size());
        metadata.put("previewTotalPages", parseResult.pages().size());
        metadata.put("previewTotalChunks", chunkResults.size());

        List<DocumentChunkPreviewDTO> chunkPreviews = new ArrayList<>();
        for (int i = 0; i < Math.min(chunkResults.size(), safeMaxChunks); i++) {
            ChunkResult chunk = chunkResults.get(i);
            chunkPreviews.add(new DocumentChunkPreviewDTO(
                    i,
                    abbreviatePreviewContent(chunk.content()),
                    chunk.headingPath(),
                    chunk.metadata() == null ? Map.of() : chunk.metadata()));
        }

        return new DocumentStructurePreviewDTO(
                doc.getId(),
                doc.getDocName(),
                doc.getFileType(),
                effectiveStrategy,
                doc.getChunkStrategy(),
                metadata,
                parseResult.pages().stream().limit(safeMaxPages).toList(),
                parseResult.segments().stream().limit(safeMaxSegments).toList(),
                chunkPreviews);
    }

    private KnowledgeBaseEntity requireKnowledgeBase(String kbId, String userId) {
        if (!StringUtils.hasText(userId)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "用户未登录");
        }
        KnowledgeBaseEntity kb = knowledgeBaseMapper.selectOne(
                new LambdaQueryWrapper<KnowledgeBaseEntity>()
                        .eq(KnowledgeBaseEntity::getId, kbId)
                        .eq(KnowledgeBaseEntity::getCreatedBy, userId)
                        .eq(KnowledgeBaseEntity::getDeleted, 0)
                        .last("limit 1"));
        if (kb == null) {
            throw ApiException.notFound("knowledge_base_not_found", "知识库不存在或无权访问");
        }
        return kb;
    }

    private KnowledgeDocumentEntity requireDocument(String docId, String userId) {
        if (!StringUtils.hasText(userId)) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "unauthorized", "用户未登录");
        }
        KnowledgeDocumentEntity doc = knowledgeDocumentMapper.selectOne(
                new LambdaQueryWrapper<KnowledgeDocumentEntity>()
                        .eq(KnowledgeDocumentEntity::getId, docId)
                        .eq(KnowledgeDocumentEntity::getCreatedBy, userId)
                        .eq(KnowledgeDocumentEntity::getDeleted, 0)
                        .last("limit 1"));
        if (doc == null) {
            throw ApiException.notFound("knowledge_document_not_found", "知识文档不存在或无权访问");
        }
        return doc;
    }

    private String normalizeStatus(String status) {
        return status == null ? "" : status.trim().toLowerCase();
    }

    private int sanitizePreviewSize(Integer requested, int defaultValue, int hardLimit) {
        if (requested == null) {
            return defaultValue;
        }
        return Math.max(1, Math.min(requested, hardLimit));
    }

    private String abbreviatePreviewContent(String content) {
        if (!StringUtils.hasText(content)) {
            return content;
        }
        return content.length() > MAX_PREVIEW_CONTENT_CHARS
                ? content.substring(0, MAX_PREVIEW_CONTENT_CHARS) + "..."
                : content;
    }
}
