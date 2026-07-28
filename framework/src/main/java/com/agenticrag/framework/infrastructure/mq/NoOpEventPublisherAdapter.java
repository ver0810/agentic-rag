package com.agenticrag.framework.infrastructure.mq;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * MQ 禁用时的空实现，保证事件发布端口始终有可用 Bean。
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "agenticrag.mq.enabled", havingValue = "false", matchIfMissing = true)
public class NoOpEventPublisherAdapter implements EventPublisherPort {

    @Override
    public void publishIngestionEvent(String docId, String taskId, String userId) {
        log.debug("MQ is disabled; dropping ingestion event: docId={}, taskId={}", docId, taskId);
    }
}
