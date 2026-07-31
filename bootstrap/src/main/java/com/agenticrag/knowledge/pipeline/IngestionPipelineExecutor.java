package com.agenticrag.knowledge.pipeline;

import com.agenticrag.knowledge.dao.entity.IngestionTaskEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeDocumentChunkLogEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeDocumentEntity;
import com.agenticrag.knowledge.dao.mapper.IngestionTaskMapper;
import com.agenticrag.knowledge.dao.mapper.KnowledgeDocumentChunkLogMapper;
import com.agenticrag.knowledge.dao.mapper.KnowledgeDocumentMapper;
import com.agenticrag.knowledge.service.IngestionTaskService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 文档摄取流水线编排器，按顺序执行各节点并记录节点级执行日志。
 */
@Slf4j
@Component
public class IngestionPipelineExecutor {

    private final List<IngestionPipelineNode> nodes;
    private final IngestionTaskService ingestionTaskService;
    private final IngestionTaskMapper ingestionTaskMapper;
    private final KnowledgeDocumentMapper knowledgeDocumentMapper;
    private final KnowledgeDocumentChunkLogMapper knowledgeDocumentChunkLogMapper;

    public IngestionPipelineExecutor(List<IngestionPipelineNode> nodes,
                                       IngestionTaskService ingestionTaskService,
                                       IngestionTaskMapper ingestionTaskMapper,
                                       KnowledgeDocumentMapper knowledgeDocumentMapper,
                                       KnowledgeDocumentChunkLogMapper knowledgeDocumentChunkLogMapper) {
        this.nodes = nodes;
        this.ingestionTaskService = ingestionTaskService;
        this.ingestionTaskMapper = ingestionTaskMapper;
        this.knowledgeDocumentMapper = knowledgeDocumentMapper;
        this.knowledgeDocumentChunkLogMapper = knowledgeDocumentChunkLogMapper;
    }

    @Transactional
    public void run(String docId) {
        String taskId = resolveTaskId(docId);
        run(docId, taskId);
    }

    @Transactional
    public void run(String docId, String taskId) {
        IngestionPipelineContext context = new IngestionPipelineContext(docId, taskId);
        long totalStart = System.nanoTime();
        try {
            for (int i = 0; i < nodes.size(); i++) {
                IngestionPipelineNode node = nodes.get(i);
                executeNode(node, i, context);
            }
            finalizeSuccess(context, totalStart);
        } catch (Exception e) {
            context.setFailure(e);
            finalizeFailure(context, totalStart, e);
            log.error("Ingestion pipeline failed: docId={}, taskId={}", docId, taskId, e);
            throw e;
        }
        log.info("Ingestion pipeline completed: docId={}, taskId={}", docId, taskId);
    }

    private void executeNode(IngestionPipelineNode node, int order, IngestionPipelineContext context) {
        String taskId = context.getTaskId();
        String nodeRecordId = null;
        long start = System.nanoTime();
        if (taskId != null) {
            IngestionTaskEntity task = ingestionTaskMapper.selectById(taskId);
            if (task != null) {
                nodeRecordId = ingestionTaskService.startTaskNode(task, node.name(), order, node.name() + " started");
            }
        }
        try {
            node.execute(context);
            long durationMs = toMillis(start);
            context.getNodeDurations().put(node.name(), durationMs);
            if (taskId != null) {
                ingestionTaskService.completeTaskNode(taskId, nodeRecordId, node.name() + " completed", null, durationMs);
            }
        } catch (Exception e) {
            long durationMs = toMillis(start);
            if (taskId != null) {
                ingestionTaskService.failTaskNode(taskId, nodeRecordId, e.getMessage(), null, durationMs);
            }
            throw e;
        }
    }

    private void finalizeSuccess(IngestionPipelineContext context, long totalStart) {
        updateDocumentStatus(context, "success", context.getSavedChunks().size());
        completeProcessLog(context, "success", null, totalStart);
    }

    private void finalizeFailure(IngestionPipelineContext context, long totalStart, Exception e) {
        updateDocumentStatus(context, "failed", null);
        completeProcessLog(context, "failed", abbreviateError(e.getMessage()), totalStart);
    }

    private void updateDocumentStatus(IngestionPipelineContext context, String status, Integer chunkCount) {
        KnowledgeDocumentEntity doc = context.getDocument();
        if (doc == null) {
            return;
        }
        doc.setStatus(status);
        if (chunkCount != null) {
            doc.setChunkCount(chunkCount);
        }
        doc.setUpdateTime(LocalDateTime.now());
        knowledgeDocumentMapper.updateById(doc);
    }

    private void completeProcessLog(IngestionPipelineContext context, String status, String errorMessage, long totalStart) {
        KnowledgeDocumentChunkLogEntity logDao = context.getProcessLog();
        if (logDao == null) {
            return;
        }
        logDao.setStatus(status);
        logDao.setErrorMessage(errorMessage);
        logDao.setTotalDuration(toMillis(totalStart));
        logDao.setExtractDuration(context.getNodeDurations().get("parse"));
        logDao.setChunkDuration(context.getNodeDurations().get("chunk"));
        logDao.setEmbedDuration(context.getNodeDurations().get("embed"));
        logDao.setPersistDuration(context.getNodeDurations().get("persist"));
        logDao.setChunkCount(context.getSavedChunks() == null ? 0 : context.getSavedChunks().size());
        logDao.setEndTime(LocalDateTime.now());
        logDao.setUpdateTime(LocalDateTime.now());
        knowledgeDocumentChunkLogMapper.updateById(logDao);
    }

    private String resolveTaskId(String docId) {
        List<IngestionTaskEntity> tasks = ingestionTaskMapper.selectList(
                new LambdaQueryWrapper<IngestionTaskEntity>()
                        .eq(IngestionTaskEntity::getSourceLocation, docId)
                        .eq(IngestionTaskEntity::getDeleted, 0)
                        .in(IngestionTaskEntity::getStatus, "QUEUED", "RUNNING", "RETRYING")
                        .orderByDesc(IngestionTaskEntity::getCreateTime)
                        .last("limit 1"));
        return tasks.isEmpty() ? null : tasks.get(0).getId();
    }

    private long toMillis(long startNanoTime) {
        return (System.nanoTime() - startNanoTime) / 1_000_000;
    }

    private String abbreviateError(String message) {
        if (!StringUtils.hasText(message)) {
            return null;
        }
        return message.length() > 1000 ? message.substring(0, 1000) : message;
    }
}
