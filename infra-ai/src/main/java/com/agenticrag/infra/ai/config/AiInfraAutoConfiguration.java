package com.agenticrag.infra.ai.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * AI 基础设施自动配置，启用各配置属性绑定
 */
@Configuration
@EnableConfigurationProperties({AiChatProperties.class, AiProviderProperties.class, EmbeddingProperties.class, RagProperties.class, AiObservabilityProperties.class})
public class AiInfraAutoConfiguration {
}
