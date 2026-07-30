package com.agenticrag.chat.service.impl;

import com.agenticrag.chat.dto.ChatEvent;
import com.agenticrag.chat.dto.ChatQueryRequest;
import com.agenticrag.chat.dto.ChatResult;
import com.agenticrag.common.ApiException;
import com.agenticrag.common.SessionIdGenerator;
import com.agenticrag.infra.ai.api.chat.AiChatFacade;
import com.agenticrag.infra.ai.api.chat.ChatRequest;
import com.agenticrag.infra.ai.model.AiChatScene;
import com.agenticrag.infra.ai.model.AiRuntimeContext;
import com.agenticrag.chat.service.ChatService;
import com.agenticrag.rag.api.RagFacade;
import com.agenticrag.rag.api.RagQueryRequest;
import com.agenticrag.rag.query.RagQueryResult;
import com.agenticrag.user.dao.entity.ConversationEntity;
import com.agenticrag.user.dao.entity.MessageEntity;
import com.agenticrag.user.dao.mapper.ConversationMapper;
import com.agenticrag.user.dao.mapper.MessageMapper;
import com.agenticrag.user.service.UserAiProviderConfigService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 聊天服务实现，支持普通对话与 RAG 知识库问答。
 * 会话懒创建：conversationId 为空时随首条消息创建；所有读写路径校验会话归属。
 */
@Slf4j
@Service
public class ChatServiceImpl implements ChatService {

    private static final String STATUS_COMPLETE = "complete";
    private static final String STATUS_ABORTED = "aborted";
    private static final String STATUS_ERROR = "error";
    private static final String DEFAULT_TITLE = "New Chat";

    private final AiChatFacade aiChatFacade;
    private final RagFacade ragFacade;
    private final UserAiProviderConfigService userAiProviderConfigService;
    private final ConversationMapper conversationMapper;
    private final MessageMapper messageMapper;
    private final ObjectMapper objectMapper;

    private final Cache<String, List<MessageEntity>> messageCache = Caffeine.newBuilder()
            .expireAfterWrite(5, TimeUnit.MINUTES)
            .maximumSize(100)
            .build();

    private final Cache<String, List<ConversationEntity>> sessionCache = Caffeine.newBuilder()
            .expireAfterWrite(2, TimeUnit.MINUTES)
            .maximumSize(50)
            .build();

    public ChatServiceImpl(AiChatFacade aiChatFacade,
                           RagFacade ragFacade,
                           UserAiProviderConfigService userAiProviderConfigService,
                           ConversationMapper conversationMapper,
                           MessageMapper messageMapper,
                           ObjectMapper objectMapper) {
        this.aiChatFacade = aiChatFacade;
        this.ragFacade = ragFacade;
        this.userAiProviderConfigService = userAiProviderConfigService;
        this.conversationMapper = conversationMapper;
        this.messageMapper = messageMapper;
        this.objectMapper = objectMapper;
    }

    @Override
    public List<ConversationEntity> listSessions(String userId) {
        return sessionCache.get(userId, id ->
                conversationMapper.selectList(
                        new LambdaQueryWrapper<ConversationEntity>()
                                .eq(ConversationEntity::getUserId, id)
                                .eq(ConversationEntity::getDeleted, 0)
                                .orderByDesc(ConversationEntity::getLastTime)
                )
        );
    }

    @Override
    public List<MessageEntity> listMessages(String conversationId, String userId) {
        requireOwnedConversation(conversationId, userId);
        return messageCache.get(conversationId, id ->
                messageMapper.selectList(
                        new LambdaQueryWrapper<MessageEntity>()
                                .eq(MessageEntity::getConversationId, id)
                                .eq(MessageEntity::getUserId, userId)
                                .eq(MessageEntity::getDeleted, 0)
                                .orderByAsc(MessageEntity::getCreateTime)
                )
        );
    }

    @Override
    public void renameSession(String conversationId, String title, String userId) {
        if (title == null || title.isBlank()) {
            throw ApiException.badRequest("invalid_title", "会话标题不能为空");
        }
        requireOwnedConversation(conversationId, userId);
        conversationMapper.update(null, new LambdaUpdateWrapper<ConversationEntity>()
                .eq(ConversationEntity::getConversationId, conversationId)
                .eq(ConversationEntity::getUserId, userId)
                .set(ConversationEntity::getTitle, title.trim()));
        sessionCache.invalidate(userId);
    }

    @Override
    public void deleteSession(String sessionId, String userId) {
        requireOwnedConversation(sessionId, userId);
        conversationMapper.update(null, new LambdaUpdateWrapper<ConversationEntity>()
                .eq(ConversationEntity::getConversationId, sessionId)
                .eq(ConversationEntity::getUserId, userId)
                .set(ConversationEntity::getDeleted, 1));
        sessionCache.invalidate(userId);
        messageCache.invalidate(sessionId);
    }

    @Override
    public ChatResult query(ChatQueryRequest request, String userId) {
        String message = requireMessage(request);
        String conversationId = resolveConversation(request.conversationId(), userId);
        saveUserMessage(conversationId, userId, message, request.scene(), request.kbId());

        AiRuntimeContext context = userAiProviderConfigService.resolveRuntimeContext(userId);
        AiChatScene chatScene = AiChatScene.fromCode(request.scene());

        if (isRagRequest(chatScene, request.kbId())) {
            RagQueryResult result = ragFacade.query(new RagQueryRequest(message, request.kbId(), userId, context, 5, conversationId));
            Map<String, Object> metadata = buildRagMessageMetadata(result, request.scene(), request.kbId());
            saveAssistantMessage(conversationId, userId, result.answer(), metadata, STATUS_COMPLETE);
            return new ChatResult(
                    result.answer(),
                    "rag",
                    request.scene(),
                    request.kbId(),
                    result.traceId(),
                    result.rewrittenQuery(),
                    result.citations(),
                    result.retrievedChunks(),
                    null,
                    conversationId);
        }

        String answer = aiChatFacade.chat(new ChatRequest(
                        chatScene,
                        message,
                        context,
                        conversationId,
                        userId)).content();
        saveAssistantMessage(conversationId, userId, answer, null, STATUS_COMPLETE);
        return new ChatResult(
                answer,
                "chat",
                request.scene(),
                request.kbId(),
                null,
                null,
                List.of(),
                List.of(),
                null,
                conversationId);
    }

    @Override
    public Flux<ChatEvent> stream(ChatQueryRequest request, String userId) {
        String message = requireMessage(request);
        boolean lazyCreated = request.conversationId() == null || request.conversationId().isBlank();
        String conversationId = resolveConversation(request.conversationId(), userId);
        saveUserMessage(conversationId, userId, message, request.scene(), request.kbId());

        AiRuntimeContext context = userAiProviderConfigService.resolveRuntimeContext(userId);
        AiChatScene chatScene = AiChatScene.fromCode(request.scene());

        Flux<ChatEvent> sessionEvent = lazyCreated
                ? Flux.just(ChatEvent.session(conversationId))
                : Flux.empty();

        StreamAssistantRecorder recorder = new StreamAssistantRecorder(conversationId, userId, request.scene(), request.kbId());

        Flux<ChatEvent> body;
        if (isRagRequest(chatScene, request.kbId())) {
            body = ragFacade.streamQuery(new RagQueryRequest(message, request.kbId(), userId, context, 5, conversationId))
                    .doOnNext(recorder::onEvent);
        } else {
            body = Flux.concat(
                    aiChatFacade.stream(new ChatRequest(
                                    chatScene,
                                    message,
                                    context,
                                    conversationId,
                                    userId))
                            .map(ChatEvent::chunk)
                            .doOnNext(recorder::onEvent),
                    Flux.just(ChatEvent.done())
            );
        }

        return Flux.concat(sessionEvent, body)
                .doOnComplete(() -> recorder.persist(STATUS_COMPLETE))
                .doOnCancel(() -> recorder.persist(STATUS_ABORTED))
                .onErrorResume(ex -> {
                    recorder.persist(STATUS_ERROR);
                    return Flux.just(ChatEvent.error(ex.getMessage()));
                });
    }

    private String requireMessage(ChatQueryRequest request) {
        if (request == null || request.message() == null || request.message().isBlank()) {
            throw ApiException.badRequest("empty_message", "消息内容不能为空");
        }
        return request.message();
    }

    private String resolveConversation(String conversationId, String userId) {
        if (conversationId == null || conversationId.isBlank()) {
            return createConversation(userId);
        }
        requireOwnedConversation(conversationId, userId);
        return conversationId;
    }

    private void requireOwnedConversation(String conversationId, String userId) {
        Long count = conversationMapper.selectCount(new LambdaQueryWrapper<ConversationEntity>()
                .eq(ConversationEntity::getConversationId, conversationId)
                .eq(ConversationEntity::getUserId, userId)
                .eq(ConversationEntity::getDeleted, 0));
        if (count == null || count == 0) {
            throw ApiException.notFound("conversation_not_found", "会话不存在");
        }
    }

    private String createConversation(String userId) {
        String sessionId = SessionIdGenerator.generate();

        ConversationEntity conversation = new ConversationEntity();
        conversation.setConversationId(sessionId);
        conversation.setUserId(userId);
        conversation.setTitle(DEFAULT_TITLE);
        conversation.setLastTime(LocalDateTime.now());
        conversationMapper.insert(conversation);

        sessionCache.invalidate(userId);
        return sessionId;
    }

    private boolean isRagRequest(AiChatScene scene, String kbId) {
        return scene == AiChatScene.RAG_QA && kbId != null && !kbId.isBlank();
    }

    private void saveUserMessage(String conversationId, String userId, String content, String scene, String kbId) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("sourceType", AiChatScene.RAG_QA.code().equals(scene) && kbId != null && !kbId.isBlank() ? "rag" : "chat");
        if (scene != null && !scene.isBlank()) {
            metadata.put("scene", scene);
        }
        if (kbId != null && !kbId.isBlank()) {
            metadata.put("kbId", kbId);
        }
        saveMessage(conversationId, userId, "user", content, metadata, STATUS_COMPLETE);

        String cleanContent = content.trim().replaceAll("\\s+", " ");
        String autoTitle = cleanContent.length() > 30 ? cleanContent.substring(0, 30) + "..." : cleanContent;
        conversationMapper.update(null, new LambdaUpdateWrapper<ConversationEntity>()
                .eq(ConversationEntity::getConversationId, conversationId)
                .eq(ConversationEntity::getTitle, DEFAULT_TITLE)
                .set(ConversationEntity::getTitle, autoTitle));
    }

    private void saveAssistantMessage(String conversationId, String userId, String content, Map<String, Object> metadata, String status) {
        saveMessage(conversationId, userId, "assistant", content, metadata, status);
    }

    private void saveMessage(String conversationId, String userId, String role, String content, Map<String, Object> metadata, String status) {
        MessageEntity message = new MessageEntity();
        message.setConversationId(conversationId);
        message.setUserId(userId);
        message.setRole(role);
        message.setContent(content);
        message.setMetadataJson(serializeMetadata(metadata));
        message.setStatus(status);
        messageMapper.insert(message);

        conversationMapper.update(null, new LambdaUpdateWrapper<ConversationEntity>()
                .eq(ConversationEntity::getConversationId, conversationId)
                .set(ConversationEntity::getLastTime, LocalDateTime.now()));

        messageCache.invalidate(conversationId);
        sessionCache.invalidate(userId);
    }

    private Map<String, Object> buildRagMessageMetadata(RagQueryResult result, String scene, String kbId) {
        Map<String, Object> metadata = new LinkedHashMap<>();
        metadata.put("sourceType", "rag");
        metadata.put("scene", scene);
        metadata.put("kbId", kbId);
        metadata.put("traceId", result.traceId());
        metadata.put("rewrittenQuery", result.rewrittenQuery());
        metadata.put("citations", result.citations());
        metadata.put("retrievedChunks", result.retrievedChunks());
        return metadata;
    }

    private String serializeMetadata(Map<String, Object> metadata) {
        if (metadata == null || metadata.isEmpty()) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(metadata);
        } catch (JsonProcessingException ignored) {
            return null;
        }
    }

    /**
     * 流式回答记录器：累积 chunk/metadata/verification，流结束（完成/中断/异常）时落库一次。
     */
    private class StreamAssistantRecorder {
        private final String conversationId;
        private final String userId;
        private final String scene;
        private final String kbId;
        private final StringBuilder fullAnswer = new StringBuilder();
        private final AtomicReference<ChatResult> metadataRef = new AtomicReference<>();
        private final AtomicReference<Object> verificationRef = new AtomicReference<>();
        private final AtomicBoolean persisted = new AtomicBoolean(false);
        private volatile boolean errorEventSeen = false;

        StreamAssistantRecorder(String conversationId, String userId, String scene, String kbId) {
            this.conversationId = conversationId;
            this.userId = userId;
            this.scene = scene;
            this.kbId = kbId;
        }

        void onEvent(ChatEvent event) {
            if ("chunk".equals(event.type())) {
                fullAnswer.append((String) event.data());
            } else if ("metadata".equals(event.type())) {
                metadataRef.set((ChatResult) event.data());
            } else if ("verification".equals(event.type())) {
                verificationRef.set(event.data());
            } else if ("error".equals(event.type())) {
                errorEventSeen = true;
            }
        }

        void persist(String status) {
            if (!persisted.compareAndSet(false, true)) {
                return;
            }
            if (errorEventSeen && STATUS_COMPLETE.equals(status)) {
                status = STATUS_ERROR;
            }
            try {
                Map<String, Object> metadata = null;
                ChatResult result = metadataRef.get();
                if (result != null) {
                    metadata = new LinkedHashMap<>();
                    metadata.put("sourceType", "rag");
                    metadata.put("scene", scene);
                    metadata.put("kbId", kbId);
                    metadata.put("traceId", result.traceId());
                    metadata.put("rewrittenQuery", result.rewrittenQuery());
                    metadata.put("citations", result.citations());
                    metadata.put("retrievedChunks", result.retrievedChunks());
                    if (verificationRef.get() != null) {
                        metadata.put("verification", verificationRef.get());
                    }
                }
                saveAssistantMessage(conversationId, userId, fullAnswer.toString(), metadata, status);
            } catch (Exception ex) {
                log.warn("Failed to persist streamed assistant message (status={}): {}", status, ex.getMessage());
            }
        }
    }
}
