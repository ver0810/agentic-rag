package com.agenticrag.rag.parser;

import java.util.Map;

/**
 * 版面块对象，表示文档页面中识别出的布局元素（文本块、表格、图片等）。
 */
public record LayoutBlock(
        String id,
        String type,
        Map<String, Float> bbox,
        String text,
        String html,
        int pageNum,
        int columnIndex,
        double confidence,
        Map<String, Object> attributes
) {}
