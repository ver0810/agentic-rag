package com.agenticrag.infrastructure.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class LocalDocumentStorageAdapterTests {

    @Test
    void shouldAllowNormalRelativePath(@TempDir Path tempDir) {
        LocalDocumentStorageAdapter adapter = createAdapter(tempDir.toString());
        adapter.store(stream("hello"), "kb-1/doc.txt", "text/plain");

        assertNotNull(adapter.load("kb-1/doc.txt"));
        adapter.delete("kb-1/doc.txt");
        assertThrows(StorageOperationException.class, () -> adapter.load("kb-1/doc.txt"));
    }

    @Test
    void shouldRejectPathTraversal(@TempDir Path tempDir) {
        LocalDocumentStorageAdapter adapter = createAdapter(tempDir.toString());

        assertThrows(StorageOperationException.class,
                () -> adapter.store(stream("evil"), "../secret.txt", "text/plain"));
        assertThrows(StorageOperationException.class,
                () -> adapter.store(stream("evil"), "kb-1/../../secret.txt", "text/plain"));
    }

    @Test
    void shouldRejectAbsolutePath(@TempDir Path tempDir) {
        LocalDocumentStorageAdapter adapter = createAdapter(tempDir.toString());

        assertThrows(StorageOperationException.class,
                () -> adapter.store(stream("evil"), "/etc/passwd", "text/plain"));
    }

    private LocalDocumentStorageAdapter createAdapter(String basePath) {
        LocalDocumentStorageAdapter adapter = new LocalDocumentStorageAdapter();
        org.springframework.test.util.ReflectionTestUtils.setField(adapter, "basePath", basePath);
        return adapter;
    }

    private ByteArrayInputStream stream(String content) {
        return new ByteArrayInputStream(content.getBytes(StandardCharsets.UTF_8));
    }
}
