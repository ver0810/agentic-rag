package com.agenticrag.knowledge.pipeline;

import com.agenticrag.infra.ai.config.EmbeddingProperties;
import com.agenticrag.infra.ai.observability.TokenCostEstimator;
import com.agenticrag.infra.ai.port.vector.VectorIndexPort;
import com.agenticrag.knowledge.dao.entity.KnowledgeChunkEntity;
import com.agenticrag.knowledge.dao.mapper.KnowledgeChunkMapper;
import com.agenticrag.knowledge.service.ChunkResult;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 流水线节点：持久化分块与向量，先清理旧数据再写入新数据。
 */
@Slf4j
@Component
@Order(5)
public class PersistChunksNode implements IngestionPipelineNode {

    private final KnowledgeChunkMapper knowledgeChunkMapper;
    private final VectorIndexPort vectorIndexPort;
    private final EmbeddingProperties embeddingProperties;
    private final TokenCostEstimator tokenCostEstimator;

    public PersistChunksNode(KnowledgeChunkMapper knowledgeChunkMapper,
                             VectorIndexPort vectorIndexPort,
                             EmbeddingProperties embeddingProperties,
                             TokenCostEstimator tokenCostEstimator) {
        this.knowledgeChunkMapper = knowledgeChunkMapper;
        this.vectorIndexPort = vectorIndexPort;
        this.embeddingProperties = embeddingProperties;
        this.tokenCostEstimator = tokenCostEstimator;
    }

    @Override
    public String name() {
        return "persist";
    }

    @Override
    public void execute(IngestionPipelineContext context) {
        var doc = context.getDocument();
        String docId = doc.getId();
        var chunks = context.getChunkResults();
        var embeddings = context.getEmbeddings();

        knowledgeChunkMapper.delete(
                new LambdaQueryWrapper<com.agenticrag.knowledge.dao.entity.KnowledgeChunkEntity>()
                        .eq(com.agenticrag.knowledge.dao.entity.KnowledgeChunkEntity::getDocId, docId));
        vectorIndexPort.deleteByDocId(docId);

        List<KnowledgeChunkEntity> savedChunks = new ArrayList<>();
        for (int i = 0; i < chunks.size(); i++) {
            String content = chunks.get(i).content();
            KnowledgeChunkEntity chunkDao = new KnowledgeChunkEntity();
            chunkDao.setKbId(doc.getKbId());
            chunkDao.setDocId(docId);
            chunkDao.setChunkIndex(i);
            chunkDao.setContent(content);
            chunkDao.setContentHash(calculateHash(content));
            chunkDao.setCharCount(content.length());
            chunkDao.setTokenCount(tokenCostEstimator.estimateTokens(content));
            chunkDao.setEnabled(1);
            chunkDao.setCreatedBy(doc.getCreatedBy());
            chunkDao.setCreateTime(LocalDateTime.now());
            chunkDao.setUpdateTime(LocalDateTime.now());
            chunkDao.setDeleted(0);
            knowledgeChunkMapper.insert(chunkDao);

            vectorIndexPort.store(
                    chunkDao.getId(),
                    chunkDao.getContent(),
                    embeddings.get(i),
                    buildVectorMetadata(doc, chunkDao, embeddings.get(i).length, chunks.get(i)));
            savedChunks.add(chunkDao);
        }
        context.setSavedChunks(savedChunks);
        log.info("Chunks persisted: docId={}, count={}", docId, savedChunks.size());
    }

    private String calculateHash(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes());
            StringBuilder hexString = new StringBuilder();
            for (byte b : hash) {
                String hex = Integer.toHexString(0xff & b);
                if (hex.length() == 1) {
                    hexString.append('0');
                }
                hexString.append(hex);
            }
            return hexString.toString();
        } catch (Exception e) {
            return null;
        }
    }

    private Map<String, Object> buildVectorMetadata(com.agenticrag.knowledge.dao.entity.KnowledgeDocumentEntity doc,
                                                  KnowledgeChunkEntity chunkDao,
                                                  int dimension,
                                                  ChunkResult chunkResult) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("kbId", doc.getKbId());
        metadata.put("docId", doc.getId());
        metadata.put("chunkId", chunkDao.getId());
        metadata.put("chunkIndex", chunkDao.getChunkIndex());
        metadata.put("docName", doc.getDocName());
        metadata.put("docType", doc.getFileType());
        metadata.put("chunkStrategy", doc.getChunkStrategy());
        metadata.put("createdBy", doc.getCreatedBy());
        metadata.put("embeddingModel", embeddingProperties.getModel());
        metadata.put("embeddingDimension", dimension);
        if (chunkResult.headingPath() != null) {
            metadata.put("headingPath", chunkResult.headingPath());
        }
        if (chunkResult.metadata() != null && !chunkResult.metadata().isEmpty()) {
            metadata.putAll(chunkResult.metadata());
        }
        return metadata;
    }
}
