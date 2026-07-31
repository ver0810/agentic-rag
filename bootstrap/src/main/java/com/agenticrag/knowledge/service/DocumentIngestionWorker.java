package com.agenticrag.knowledge.service;

import com.agenticrag.knowledge.dao.entity.IngestionTaskEntity;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.env.Environment;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.lang.management.ManagementFactory;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/**
 * 文档摄取工作线程，定时轮询待处理任务并执行文档解析、分块、嵌入和持久化流水线。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "agenticrag.ingestion.poll-enabled", havingValue = "true", matchIfMissing = true)
public class DocumentIngestionWorker {

    private final IngestionTaskService ingestionTaskService;
    private final KnowledgeBaseService knowledgeBaseService;
    private final Environment environment;
    private final ObjectMapper objectMapper;
    private final String workerId;

    public DocumentIngestionWorker(IngestionTaskService ingestionTaskService,
                                   KnowledgeBaseService knowledgeBaseService,
                                   Environment environment,
                                   ObjectMapper objectMapper) {
        this.ingestionTaskService = ingestionTaskService;
        this.knowledgeBaseService = knowledgeBaseService;
        this.environment = environment;
        this.objectMapper = objectMapper;
        this.workerId = buildWorkerId();
    }

    @Scheduled(fixedDelayString = "${agenticrag.ingestion.poll-delay-ms:30000}")
    public void pollAndProcess() {
        String datasourceUrl;
        try {
            datasourceUrl = environment.getProperty("spring.datasource.url");
        } catch (Exception ignored) {
            return;
        }
        if (!StringUtils.hasText(datasourceUrl) || !datasourceUrl.startsWith("jdbc:")) {
            return;
        }
        while (true) {
            IngestionTaskEntity task = ingestionTaskService.claimNextQueuedTask(workerId);
            if (task == null) {
                return;
            }
            ScheduledExecutorService heartbeatExecutor = Executors.newSingleThreadScheduledExecutor(r -> {
                Thread thread = new Thread(r, "ingestion-heartbeat");
                thread.setDaemon(true);
                return thread;
            });
            ScheduledFuture<?> heartbeat = heartbeatExecutor.scheduleAtFixedRate(
                    () -> ingestionTaskService.renewLease(task.getId(), workerId),
                    10,
                    10,
                    TimeUnit.SECONDS);
            try {
                log.info("Processing ingestion task: taskId={}, sourceLocation={}", task.getId(), task.getSourceLocation());
                knowledgeBaseService.processDocument(task.getSourceLocation());
                Integer chunkCount = knowledgeBaseService.getDocumentChunkCount(task.getSourceLocation());
                ingestionTaskService.markSuccess(task, chunkCount);
            } catch (Exception ex) {
                boolean retryable = isRetryable(ex);
                ingestionTaskService.markFailed(task, ex.getMessage(), retryable);
                log.error("Ingestion task failed: taskId={}, retryable={}", task.getId(), retryable, ex);
            } finally {
                heartbeat.cancel(true);
                heartbeatExecutor.shutdownNow();
            }
        }
    }

    private boolean isRetryable(Throwable ex) {
        Throwable cause = ex;
        while (cause != null) {
            if (cause instanceof java.nio.file.NoSuchFileException) {
                return false;
            }
            cause = cause.getCause();
        }
        return true;
    }

    private String buildWorkerId() {
        String runtimeName = ManagementFactory.getRuntimeMXBean().getName();
        String prefix = "worker-" + runtimeName.replace('@', '-');
        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String candidate = prefix + "-" + suffix;
        return candidate.length() > 64 ? candidate.substring(0, 64) : candidate;
    }
}
