package com.agenticrag.infra.ai.port.storage;

import java.io.InputStream;

/**
 * 文档存储端口，定义文档的上传、读取、删除与 URL 获取接口规范
 */
public interface DocumentStoragePort {

    String store(InputStream inputStream, String path, String contentType);

    InputStream load(String path);

    void delete(String path);

    String getUrl(String path);
}
