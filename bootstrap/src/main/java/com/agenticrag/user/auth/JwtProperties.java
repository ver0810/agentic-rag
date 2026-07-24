package com.agenticrag.user.auth;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 配置属性，包括签名密钥和访问/刷新令牌的过期时间。
 */
@ConfigurationProperties(prefix = "agenticrag.auth.jwt")
public class JwtProperties {

    private String secret;

    private long accessExpireSeconds;

    private long refreshExpireSeconds;

    public String getSecret() {
        return secret;
    }

    public void setSecret(String secret) {
        this.secret = secret;
    }

    public long getAccessExpireSeconds() {
        return accessExpireSeconds;
    }

    public void setAccessExpireSeconds(long accessExpireSeconds) {
        this.accessExpireSeconds = accessExpireSeconds;
    }

    public long getRefreshExpireSeconds() {
        return refreshExpireSeconds;
    }

    public void setRefreshExpireSeconds(long refreshExpireSeconds) {
        this.refreshExpireSeconds = refreshExpireSeconds;
    }
}
