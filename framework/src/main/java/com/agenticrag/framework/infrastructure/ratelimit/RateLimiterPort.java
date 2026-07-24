package com.agenticrag.framework.infrastructure.ratelimit;

/**
 * 限流器端口，定义基于令牌桶算法的限流接口规范
 */
public interface RateLimiterPort {

    boolean tryAcquire(String key, int capacity, int refillPerMinute);

    boolean tryAcquire(String key);
}
