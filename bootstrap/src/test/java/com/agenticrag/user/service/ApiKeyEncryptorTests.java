package com.agenticrag.user.service;

import org.jasypt.encryption.StringEncryptor;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ApiKeyEncryptorTests {

    private final StringEncryptor stringEncryptor = mock(StringEncryptor.class);
    private final ApiKeyEncryptor apiKeyEncryptor = new ApiKeyEncryptor(stringEncryptor);

    @Test
    void shouldEncryptPlainApiKey() {
        String plain = "sk-test-api-key-12345";
        when(stringEncryptor.encrypt(plain)).thenReturn("encrypted-value");

        String encrypted = apiKeyEncryptor.encrypt(plain);

        assertEquals("ENC(encrypted-value)", encrypted);
        assertTrue(apiKeyEncryptor.isEncrypted(encrypted));
        verify(stringEncryptor).encrypt(plain);
    }

    @Test
    void shouldDecryptWrappedApiKey() {
        String encrypted = "ENC(encrypted-value)";
        when(stringEncryptor.decrypt("encrypted-value")).thenReturn("sk-test-api-key-12345");

        String plain = apiKeyEncryptor.decrypt(encrypted);

        assertEquals("sk-test-api-key-12345", plain);
        verify(stringEncryptor).decrypt("encrypted-value");
    }

    @Test
    void shouldNotDoubleEncryptAlreadyEncryptedValue() {
        String encrypted = "ENC(encrypted-value)";

        String result = apiKeyEncryptor.encrypt(encrypted);

        assertEquals(encrypted, result);
        verify(stringEncryptor, never()).encrypt(anyString());
    }

    @Test
    void shouldReturnNullOrEmptyAsIs() {
        assertNull(apiKeyEncryptor.encrypt(null));
        assertEquals("", apiKeyEncryptor.encrypt(""));
        assertNull(apiKeyEncryptor.decrypt(null));
        assertEquals("", apiKeyEncryptor.decrypt(""));
    }

    @Test
    void shouldDecryptPlainValueAsIs() {
        String plain = "not-encrypted-value";
        assertEquals(plain, apiKeyEncryptor.decrypt(plain));
        assertFalse(apiKeyEncryptor.isEncrypted(plain));
        verify(stringEncryptor, never()).decrypt(anyString());
    }
}
