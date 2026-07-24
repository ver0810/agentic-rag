package com.agenticrag.rag.parser;

import java.util.Map;

/**
 * 逻辑段对象，表示文档中的结构化内容单元（标题、段落、表格、列表等）。
 */
public record LogicalSegment(
        String id,
        String type,
        String content,
        String headingPath,
        int startOrder,
        int endOrder,
        Map<String, Object> metadata
) {}
