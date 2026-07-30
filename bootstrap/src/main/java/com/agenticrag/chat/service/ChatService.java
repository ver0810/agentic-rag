package com.agenticrag.chat.service;

import com.agenticrag.chat.dto.ChatEvent;
import com.agenticrag.chat.dto.ChatQueryRequest;
import com.agenticrag.chat.dto.ChatResult;
import com.agenticrag.user.dao.entity.ConversationEntity;
import com.agenticrag.user.dao.entity.MessageEntity;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 聊天服务接口，提供会话管理、消息查询、结构化问答及流式问答功能。
 * conversationId 为空时由实现懒创建会话。
 */
public interface ChatService {

    List<ConversationEntity> listSessions(String userId);

    List<MessageEntity> listMessages(String conversationId, String userId);

    void renameSession(String conversationId, String title, String userId);

    void deleteSession(String sessionId, String userId);

    ChatResult query(ChatQueryRequest request, String userId);

    Flux<ChatEvent> stream(ChatQueryRequest request, String userId);
}
