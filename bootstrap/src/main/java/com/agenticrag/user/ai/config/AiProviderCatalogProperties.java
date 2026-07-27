package com.agenticrag.user.ai.config;

import com.agenticrag.user.ai.dto.AiProviderCatalog;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * AI 供应商目录配置属性，支持通过 YAML 外部化配置提供商列表。
 */
@ConfigurationProperties(prefix = "agenticrag.ai.providers-catalog")
public class AiProviderCatalogProperties {

    private Map<String, AiProviderCatalog> providers = new LinkedHashMap<>();

    public Map<String, AiProviderCatalog> getProviders() {
        return providers;
    }

    public void setProviders(Map<String, AiProviderCatalog> providers) {
        this.providers = providers == null ? new LinkedHashMap<>() : providers;
    }

    public AiProviderCatalog getProvider(String provider) {
        return providers.get(provider);
    }
}
