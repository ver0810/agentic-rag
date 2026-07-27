package com.agenticrag.ragtrace.controller;

import com.agenticrag.ragtrace.dto.RagTraceRunDTO;
import com.agenticrag.ragtrace.service.RagTraceService;
import com.agenticrag.user.auth.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * RAG 链路追踪控制器，查询每次 RAG 查询的完整执行链路。
 * 主要端点：GET /api/rag/traces、GET /api/rag/traces/{traceId}。
 */
@Tag(name = "RAG 链路追踪", description = "查询 RAG 查询的完整执行链路")
@RestController
@RequestMapping("/api/rag/traces")
public class RagTraceController {

    private final RagTraceService ragTraceService;

    public RagTraceController(RagTraceService ragTraceService) {
        this.ragTraceService = ragTraceService;
    }

    @Operation(summary = "列出 RAG 链路追踪记录")
    @GetMapping
    public ResponseEntity<List<RagTraceRunDTO>> list(@CurrentUser String userId,
                                                     @RequestParam(name = "limit", required = false) Integer limit) {
        return ResponseEntity.ok(ragTraceService.listRuns(userId, limit == null ? 20 : limit));
    }

    @Operation(summary = "获取单条 RAG 链路追踪详情")
    @GetMapping("/{traceId}")
    public ResponseEntity<RagTraceRunDTO> detail(@CurrentUser String userId,
                                                 @PathVariable String traceId) {
        return ResponseEntity.ok(ragTraceService.getRun(userId, traceId));
    }
}
