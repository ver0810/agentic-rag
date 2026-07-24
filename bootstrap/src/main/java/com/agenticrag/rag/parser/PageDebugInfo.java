package com.agenticrag.rag.parser;

import java.util.List;
import java.util.Map;

/**
 * 页面调试信息，包含页面中识别出的版面块及其元数据。
 */
public record PageDebugInfo(
        int pageNum,
        int columnCount,
        List<LayoutBlock> blocks,
        Map<String, Object> metadata
) {}
