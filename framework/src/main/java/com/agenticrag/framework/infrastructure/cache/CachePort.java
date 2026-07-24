package com.agenticrag.framework.infrastructure.cache;

/**
 * 缓存端口，定义嵌入向量缓存与检索结果缓存的接口规范
 */
public interface CachePort {

    float[] getEmbedding(String text);

    void putEmbedding(String text, float[] embedding);

    Object getSearchResults(String cacheKey);

    void putSearchResults(String cacheKey, Object results);

    <T> T get(String key, Class<T> type);

    void set(String key, Object value, long ttlSeconds);

    void delete(String key);
}
