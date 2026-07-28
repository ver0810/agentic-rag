package com.agenticrag.chat.dto;

/**
 * 聊天问答请求，conversationId 为空时由后端懒创建会话。
 */
public record ChatQueryRequest(
        String message,
        String conversationId,
        String scene,
        String kbId
) {
}
