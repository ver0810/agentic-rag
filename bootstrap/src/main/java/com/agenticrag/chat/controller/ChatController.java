package com.agenticrag.chat.controller;

import com.agenticrag.chat.dto.ChatEvent;
import com.agenticrag.chat.dto.ChatQueryRequest;
import com.agenticrag.chat.dto.ChatResult;
import com.agenticrag.chat.dto.RenameSessionRequest;
import com.agenticrag.chat.service.ChatService;
import com.agenticrag.user.auth.CurrentUser;
import com.agenticrag.user.dao.entity.ConversationEntity;
import com.agenticrag.user.dao.entity.MessageEntity;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.util.List;

/**
 * 聊天控制器，管理用户会话与消息交互。
 * 问答入口统一为 POST /chat/query（结构化）与 POST /chat/stream（SSE），
 * conversationId 为空时后端懒创建会话，并在响应/首个 SSE 事件中返回。
 */
@RestController
@RequestMapping("/chat")
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "聊天会话", description = "会话管理与结构化/流式问答")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @Operation(summary = "列出当前用户的聊天会话")
    @ApiResponse(responseCode = "200", description = "返回会话列表")
    @GetMapping("/sessions")
    public ResponseEntity<List<ConversationEntity>> listSessions(@CurrentUser String userId) {
        return ResponseEntity.ok(chatService.listSessions(userId));
    }

    @Operation(summary = "查询会话消息列表")
    @ApiResponse(responseCode = "200", description = "返回消息列表")
    @GetMapping("/sessions/{conversationId}/messages")
    public ResponseEntity<List<MessageEntity>> listMessages(@PathVariable @Parameter(description = "会话 ID") String conversationId,
                                                            @CurrentUser String userId) {
        return ResponseEntity.ok(chatService.listMessages(conversationId, userId));
    }

    @Operation(summary = "重命名会话")
    @ApiResponse(responseCode = "200", description = "重命名成功")
    @PatchMapping("/sessions/{conversationId}")
    public ResponseEntity<Void> renameSession(@PathVariable @Parameter(description = "会话 ID") String conversationId,
                                              @RequestBody RenameSessionRequest request,
                                              @CurrentUser String userId) {
        chatService.renameSession(conversationId, request.title(), userId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "删除会话")
    @ApiResponse(responseCode = "200", description = "删除成功")
    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> deleteSession(@PathVariable @Parameter(description = "会话 ID") String sessionId,
                                              @CurrentUser String userId) {
        chatService.deleteSession(sessionId, userId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "结构化聊天问答")
    @ApiResponse(responseCode = "200", description = "返回 ChatResult（含 conversationId）")
    @PostMapping("/query")
    public ResponseEntity<ChatResult> query(@RequestBody ChatQueryRequest request,
                                            @CurrentUser String userId) {
        return ResponseEntity.ok(chatService.query(request, userId));
    }

    @Operation(summary = "流式聊天问答")
    @ApiResponse(responseCode = "200", description = "返回 SSE 流：session? → metadata? → chunk* → verification? → done|error")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ChatEvent> stream(@RequestBody ChatQueryRequest request,
                                  @CurrentUser String userId) {
        return chatService.stream(request, userId);
    }
}
