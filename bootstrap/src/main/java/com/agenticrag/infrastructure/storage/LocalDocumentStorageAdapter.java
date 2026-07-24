package com.agenticrag.infrastructure.storage;

import com.agenticrag.infra.ai.port.storage.DocumentStoragePort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * 本地文件存储适配器，将上传的文档存储到本地文件系统并提供加载与删除能力。
 */
@Slf4j
@Component
public class LocalDocumentStorageAdapter implements DocumentStoragePort {

    @Value("${agenticrag.storage.local.base-path:./uploads}")
    private String basePath;

    @Override
    public String store(InputStream inputStream, String path, String contentType) {
        try {
            Path filePath = Path.of(basePath, path);
            Files.createDirectories(filePath.getParent());
            Files.copy(inputStream, filePath, StandardCopyOption.REPLACE_EXISTING);
            log.info("Stored file: {}", filePath.toAbsolutePath());
            return path;
        } catch (IOException e) {
            throw new StorageOperationException("Failed to store file: " + path, e);
        }
    }

    @Override
    public InputStream load(String path) {
        try {
            Path filePath = Path.of(basePath, path);
            log.info("Loading file: {}", filePath.toAbsolutePath());
            return Files.newInputStream(filePath);
        } catch (IOException e) {
            throw new StorageOperationException("Failed to load file: " + path + " (base-path: " + basePath + ")", e);
        }
    }

    @Override
    public void delete(String path) {
        try {
            Files.deleteIfExists(Path.of(basePath, path));
        } catch (IOException e) {
            throw new StorageOperationException("Failed to delete file: " + path, e);
        }
    }

    @Override
    public String getUrl(String path) {
        return "/api/files/" + path;
    }
}
