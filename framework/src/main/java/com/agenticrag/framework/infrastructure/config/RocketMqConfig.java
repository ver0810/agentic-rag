package com.agenticrag.framework.infrastructure.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RocketMQ 配置，定义文档摄入与评估事件绑定的 Topic 与消费组
 */
@Configuration
public class RocketMqConfig {

    @Bean
    @ConfigurationProperties(prefix = "agenticrag.event.ingestion")
    public EventBindingProperties ingestionEventBinding() {
        return new EventBindingProperties();
    }

    @Bean
    @ConfigurationProperties(prefix = "agenticrag.event.evaluation")
    public EventBindingProperties evaluationEventBinding() {
        return new EventBindingProperties();
    }

    @Data
    public static class EventBindingProperties {
        private String topic;
        private String consumerGroup;
    }
}
