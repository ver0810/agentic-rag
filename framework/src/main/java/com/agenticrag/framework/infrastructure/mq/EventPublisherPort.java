package com.agenticrag.framework.infrastructure.mq;

/**
 * 事件发布端口，定义异步事件发布的接口规范
 */
public interface EventPublisherPort {

    void publishIngestionEvent(String docId, String taskId, String userId);
}
