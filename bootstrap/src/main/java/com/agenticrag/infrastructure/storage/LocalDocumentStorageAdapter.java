package com.agenticrag.infrastructure.storage;

import com.agenticrag.infra.ai.port.storage.DocumentStoragePort;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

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
            Path filePath = resolveSafePath(path);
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
            Path filePath = resolveSafePath(path);
            log.info("Loading file: {}", filePath.toAbsolutePath());
            return Files.newInputStream(filePath);
        } catch (IOException e) {
            throw new StorageOperationException("Failed to load file: " + path + " (base-path: " + basePath + ")", e);
        }
    }

    @Override
    public void delete(String path) {
        try {
            Files.deleteIfExists(resolveSafePath(path));
        } catch (IOException e) {
            throw new StorageOperationException("Failed to delete file: " + path, e);
        }
    }

    @Override
    public String getUrl(String path) {
        return "/api/files/" + path;
    }

    private Path resolveSafePath(String path) {
        if (!StringUtils.hasText(path)) {
            throw new StorageOperationException("File path cannot be empty");
        }
        if (path.contains("..") || Path.of(path).isAbsolute()) {
            throw new StorageOperationException("Invalid file path: " + path);
        }
        Path base = Path.of(basePath).toAbsolutePath().normalize();
        Path resolved = base.resolve(path).normalize();
        if (!resolved.startsWith(base)) {
            throw new StorageOperationException("Path traversal detected: " + path);
        }
        return resolved;
    }
}
