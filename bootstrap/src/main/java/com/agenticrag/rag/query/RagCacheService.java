package com.agenticrag.rag.query;

import com.agenticrag.framework.infrastructure.cache.CachePort;
import com.agenticrag.infra.ai.port.vector.VectorIndexPort;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Service;
import org.springframework.util.DigestUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * RAG 缓存服务，提供嵌入向量和检索结果的本地+Redis 两级缓存加速。
 */
@Service
public class RagCacheService {

    private final CachePort cachePort;

    private final Cache<String, float[]> embeddingCache = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .maximumSize(500)
            .build();

    private final Cache<String, List<? extends VectorIndexPort.SearchResult>> resultCache = Caffeine.newBuilder()
            .expireAfterWrite(2, TimeUnit.MINUTES)
            .maximumSize(200)
            .build();

    public RagCacheService(CachePort cachePort) {
        this.cachePort = cachePort;
    }

    public float[] getEmbedding(String text) {
        String key = DigestUtils.md5DigestAsHex(text.getBytes(StandardCharsets.UTF_8));
        float[] cached = embeddingCache.getIfPresent(key);
        if (cached != null) {
            return cached;
        }
        float[] redis = cachePort.getEmbedding(key);
        if (redis != null) {
            embeddingCache.put(key, redis);
        }
        return redis;
    }

    public void putEmbedding(String text, float[] embedding) {
        String key = DigestUtils.md5DigestAsHex(text.getBytes(StandardCharsets.UTF_8));
        embeddingCache.put(key, embedding);
        cachePort.putEmbedding(key, embedding);
    }

    @SuppressWarnings("unchecked")
    public List<? extends VectorIndexPort.SearchResult> getResults(String cacheKey) {
        List<? extends VectorIndexPort.SearchResult> cached = resultCache.getIfPresent(cacheKey);
        if (cached != null) {
            return cached;
        }
        Object redis = cachePort.getSearchResults(cacheKey);
        if (redis instanceof List<?> list && !list.isEmpty()) {
            resultCache.put(cacheKey, (List<VectorIndexPort.SearchResult>) (List<?>) list);
            return (List<VectorIndexPort.SearchResult>) (List<?>) list;
        }
        return null;
    }

    public void putResults(String cacheKey, List<? extends VectorIndexPort.SearchResult> results) {
        resultCache.put(cacheKey, results);
        cachePort.putSearchResults(cacheKey, results);
    }

    public static String buildResultCacheKey(String query, String kbId, int topK) {
        return kbId + ":" + topK + ":" + DigestUtils.md5DigestAsHex(query.getBytes(StandardCharsets.UTF_8));
    }
}
