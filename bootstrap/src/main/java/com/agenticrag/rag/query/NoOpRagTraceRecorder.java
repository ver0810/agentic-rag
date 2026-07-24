package com.agenticrag.rag.query;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.UUID;

/**
 * 无操作 RAG 跟踪记录器，当未启用 trace 持久化时作为默认回退实现。
 */
@Service
@ConditionalOnMissingBean(RagTraceRecorder.class)
public class NoOpRagTraceRecorder implements RagTraceRecorder {

    @Override
    public String startRun(String traceName, String entryMethod, String conversationId, String userId, Map<String, Object> extraData) {
        return UUID.randomUUID().toString().replace("-", "");
    }

    @Override
    public void completeRun(String traceId, Map<String, Object> extraData) {
    }

    @Override
    public void failRun(String traceId, String errorMessage, Map<String, Object> extraData) {
    }

    @Override
    public String startNode(String traceId, String nodeType, String nodeName, Map<String, Object> extraData) {
        return UUID.randomUUID().toString().replace("-", "");
    }

    @Override
    public void completeNode(String traceId, String nodeId, Map<String, Object> extraData) {
    }

    @Override
    public void failNode(String traceId, String nodeId, String errorMessage, Map<String, Object> extraData) {
    }
}
