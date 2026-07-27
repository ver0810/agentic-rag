package com.agenticrag.user.service;

import org.jasypt.encryption.StringEncryptor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * 用户 API Key 加密/解密服务。
 * 采用 Jasypt 标准 ENC(...) 包装，自动识别已加密值避免重复加密。
 */
@Component
public class ApiKeyEncryptor {

    private static final String ENCRYPTED_PREFIX = "ENC(";
    private static final String ENCRYPTED_SUFFIX = ")";

    private final StringEncryptor stringEncryptor;

    public ApiKeyEncryptor(StringEncryptor stringEncryptor) {
        this.stringEncryptor = stringEncryptor;
    }

    public String encrypt(String plainApiKey) {
        if (!StringUtils.hasText(plainApiKey)) {
            return plainApiKey;
        }
        if (isEncrypted(plainApiKey)) {
            return plainApiKey;
        }
        return ENCRYPTED_PREFIX + stringEncryptor.encrypt(plainApiKey) + ENCRYPTED_SUFFIX;
    }

    public String decrypt(String encryptedApiKey) {
        if (!StringUtils.hasText(encryptedApiKey)) {
            return encryptedApiKey;
        }
        if (!isEncrypted(encryptedApiKey)) {
            return encryptedApiKey;
        }
        String wrapped = encryptedApiKey.substring(ENCRYPTED_PREFIX.length(), encryptedApiKey.length() - ENCRYPTED_SUFFIX.length());
        return stringEncryptor.decrypt(wrapped);
    }

    public boolean isEncrypted(String apiKey) {
        return StringUtils.hasText(apiKey)
                && apiKey.startsWith(ENCRYPTED_PREFIX)
                && apiKey.endsWith(ENCRYPTED_SUFFIX);
    }
}
