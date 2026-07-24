package com.agenticrag.knowledge.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * 知识文档异步处理服务，通过 @Async 注解将文档处理任务提交到线程池异步执行。
 */
@Slf4j
@Service
public class KnowledgeDocumentProcessingService {

    private final KnowledgeBaseService knowledgeBaseService;

    public KnowledgeDocumentProcessingService(KnowledgeBaseService knowledgeBaseService) {
        this.knowledgeBaseService = knowledgeBaseService;
    }

    @Async("knowledgeProcessingExecutor")
    public void processAsync(String docId) {
        try {
            knowledgeBaseService.processDocument(docId);
        } catch (Exception ex) {
            log.error("Asynchronous knowledge document processing failed: docId={}", docId, ex);
        }
    }
}
