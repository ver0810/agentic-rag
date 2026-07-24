package com.agenticrag.user.auth;

/**
 * 认证相关常量，定义当前用户请求属性键、令牌前缀及令牌类型。
 */
public final class AuthConstants {

    public static final String CURRENT_USER = "currentUser";
    public static final String TOKEN_PREFIX = "Bearer ";
    public static final String ACCESS_TOKEN_TYPE = "access";
    public static final String REFRESH_TOKEN_TYPE = "refresh";

    private AuthConstants() {
    }
}
