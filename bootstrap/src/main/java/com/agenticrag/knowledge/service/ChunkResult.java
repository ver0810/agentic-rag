package com.agenticrag.knowledge.service;

import java.util.List;
import java.util.Map;

/**
 * 分块结果，包含分块文本内容、标题路径和元数据信息。
 */
public record ChunkResult(
        String content,
        String headingPath,
        Map<String, Object> metadata
) {
    public ChunkResult(String content, String headingPath) {
        this(content, headingPath, Map.of());
    }
}
