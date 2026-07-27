package com.agenticrag.knowledge.controller;

import com.agenticrag.knowledge.dto.IngestionTaskDTO;
import com.agenticrag.knowledge.service.IngestionTaskService;
import com.agenticrag.user.auth.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 文档解析任务控制器，查询和重试文档处理任务。
 * 主要端点：GET /api/ingestion/tasks/{taskId}、POST /api/ingestion/tasks/{taskId}/retry。
 */
@Tag(name = "摄取任务", description = "查询与重试文档处理任务")
@RestController
@RequestMapping("/api/ingestion/tasks")
public class IngestionTaskController {

    private final IngestionTaskService ingestionTaskService;

    public IngestionTaskController(IngestionTaskService ingestionTaskService) {
        this.ingestionTaskService = ingestionTaskService;
    }

    @Operation(summary = "获取摄取任务详情")
    @GetMapping("/{taskId}")
    public ResponseEntity<IngestionTaskDTO> getTask(@PathVariable String taskId,
                                                    @CurrentUser String userId) {
        return ResponseEntity.ok(ingestionTaskService.getTask(taskId, userId));
    }

    @Operation(summary = "重试摄取任务")
    @PostMapping("/{taskId}/retry")
    public ResponseEntity<Map<String, String>> retry(@PathVariable String taskId,
                                                     @CurrentUser String userId) {
        String newTaskId = ingestionTaskService.retryTask(taskId, userId);
        return ResponseEntity.accepted().body(Map.of(
                "message", "Task retry queued",
                "taskId", newTaskId));
    }
}
