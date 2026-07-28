package com.agenticrag.infra.ai.config;

import jakarta.annotation.PostConstruct;
import lombok.Data;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * AI 提供商配置属性，映射 agenticrag.ai 前缀，管理多供应商端点与密钥
 */
@Data
@ConfigurationProperties(prefix = "agenticrag.ai")
public class AiProviderProperties {

    private String defaultProvider = "openai";
    private Map<String, ProviderConfig> providers = new HashMap<>();

    @PostConstruct
    public void validate() {
        if (!providers.containsKey(defaultProvider)) {
            throw new IllegalStateException(
                    "Default provider '" + defaultProvider + "' is not configured in providers map");
        }
        providers.forEach((name, config) -> {
            Assert.hasText(config.getBaseUrl(), "Provider '" + name + "' baseUrl cannot be empty");
            Assert.hasText(config.getApiKey(), "Provider '" + name + "' apiKey cannot be empty");
        });
    }

    public String getDefaultProvider() {
        return defaultProvider;
    }

    public void setDefaultProvider(String defaultProvider) {
        this.defaultProvider = defaultProvider;
    }

    public Map<String, ProviderConfig> getProviders() {
        return providers;
    }

    public void setProviders(Map<String, ProviderConfig> providers) {
        this.providers = providers;
    }

    public ProviderConfig getProvider(String provider) {
        Assert.hasText(provider, "Provider name cannot be empty");
        ProviderConfig config = providers.get(provider);
        if (config == null) {
            throw new IllegalArgumentException("No configuration found for provider: " + provider +
                    ". Available providers: " + providers.keySet());
        }
        return config;
    }

    @Data
    public static class ProviderConfig {
        private String baseUrl;
        private String apiKey;
        private String chatModel;
        private String embeddingModel;
        private String completionsPath;
        private String embeddingsPath;
        private String modelsPath;
    }
}