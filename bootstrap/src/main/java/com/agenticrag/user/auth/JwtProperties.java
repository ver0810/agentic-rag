package com.agenticrag.user.auth;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * JWT 配置属性，包括签名密钥和访问/刷新令牌的过期时间。
 */
@Data
@ConfigurationProperties(prefix = "agenticrag.auth.jwt")
public class JwtProperties {

    private String secret;
    private long accessExpireSeconds;
    private long refreshExpireSeconds;
}
