package com.agenticrag.infra.ai.port.memory;

import java.util.List;

/**
 * 对话记忆端口，定义会话消息持久化与查询的接口规范
 */
public interface ConversationMemoryPort {

    List<? extends MemoryMessage> getRecentMessages(String conversationId, int limit);

    interface MemoryMessage {
        String role();

        String content();
    }
}
