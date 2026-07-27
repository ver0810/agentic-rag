package com.agenticrag.chat.controller;

import com.agenticrag.chat.dto.ChatEvent;
import com.agenticrag.chat.dto.ChatResult;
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
import java.util.Map;

/**
 * 聊天控制器，管理用户会话与消息交互。
 * 主要端点：POST /chat（普通问答）、POST /chat/stream（流式问答）、
 * GET /chat/sessions、GET /chat/messages、PUT /chat/session/{id}/title、
 * POST /chat/session/new、DELETE /chat/session/{sessionId}。
 */
@RestController
@RequestMapping("/chat")
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "聊天会话", description = "会话管理与普通/流式问答")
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
    @GetMapping("/messages")
    public ResponseEntity<List<MessageEntity>> listMessages(@RequestParam @Parameter(description = "会话 ID") String conversationId,
                                                          @CurrentUser String userId) {
        return ResponseEntity.ok(chatService.listMessages(conversationId, userId));
    }

    @Operation(summary = "重命名会话")
    @ApiResponse(responseCode = "200", description = "重命名成功")
    @PutMapping("/session/{conversationId}/title")
    public ResponseEntity<Void> renameSession(@PathVariable @Parameter(description = "会话 ID") String conversationId,
                                              @RequestParam @Parameter(description = "新标题") String title,
                                              @CurrentUser String userId) {
        chatService.renameSession(conversationId, title, userId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "创建新会话")
    @ApiResponse(responseCode = "200", description = "返回新会话 ID")
    @PostMapping("/session/new")
    public ResponseEntity<Map<String, String>> newSession(@CurrentUser String userId) {
        String sessionId = chatService.createSession(userId);
        return ResponseEntity.ok(Map.of(
                "sessionId", sessionId,
                "message", "会话创建成功"
        ));
    }

    @Operation(summary = "删除会话")
    @ApiResponse(responseCode = "200", description = "删除成功")
    @DeleteMapping("/session/{sessionId}")
    public ResponseEntity<Void> deleteSession(@PathVariable @Parameter(description = "会话 ID") String sessionId,
                                              @CurrentUser String userId) {
        chatService.deleteSession(sessionId, userId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "普通聊天问答")
    @ApiResponse(responseCode = "200", description = "返回 AI 回复文本")
    @PostMapping
    public String chat(@RequestParam(name = "message") @Parameter(description = "用户消息") String message,
                       @RequestParam(name = "scene", required = false) @Parameter(description = "聊天场景") String scene,
                       @RequestParam(name = "kbId", required = false) @Parameter(description = "关联知识库 ID") String kbId,
                       @CurrentUser String userId,
                       @RequestParam(name = "conversationId") @Parameter(description = "会话 ID") String conversationId) {
        return chatService.chat(message, scene, kbId, userId, conversationId);
    }

    @Operation(summary = "结构化聊天问答")
    @ApiResponse(responseCode = "200", description = "返回 ChatResult")
    @PostMapping("/query")
    public ResponseEntity<ChatResult> query(@RequestBody QueryRequest request,
                                            @CurrentUser String userId) {
        return ResponseEntity.ok(chatService.query(
                request.message(),
                request.scene(),
                request.kbId(),
                userId,
                request.conversationId()));
    }

    @Operation(summary = "流式聊天问答")
    @ApiResponse(responseCode = "200", description = "返回 SSE 流")
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ChatEvent> stream(@RequestParam(name = "message") @Parameter(description = "用户消息") String message,
                                  @RequestParam(name = "scene", required = false) @Parameter(description = "聊天场景") String scene,
                                  @RequestParam(name = "kbId", required = false) @Parameter(description = "关联知识库 ID") String kbId,
                                  @CurrentUser String userId,
                                  @RequestParam(name = "conversationId") @Parameter(description = "会话 ID") String conversationId) {
        return chatService.stream(message, scene, kbId, userId, conversationId);
    }

    public record QueryRequest(String message, String conversationId, String scene, String kbId) {}
}
