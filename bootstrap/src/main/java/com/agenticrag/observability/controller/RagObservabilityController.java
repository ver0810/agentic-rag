package com.agenticrag.observability.controller;

import com.agenticrag.observability.dto.RagAlertDispatchResultDTO;
import com.agenticrag.observability.dto.RagObservabilityAlertDTO;
import com.agenticrag.observability.dto.RagObservabilityMetricsDTO;
import com.agenticrag.observability.dto.RagObservabilitySummaryDTO;
import com.agenticrag.observability.service.RagObservabilityService;
import com.agenticrag.user.auth.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * RAG 可观测性控制器，提供系统监控指标、告警和汇总报告。
 * 主要端点：GET /api/rag/observability/metrics、GET /api/rag/observability/alerts、
 * GET /api/rag/observability/summary、POST /api/rag/observability/alerts/dispatch。
 */
@Tag(name = "RAG 可观测性", description = "系统监控指标、告警与汇总报告")
@RestController
@RequestMapping("/api/rag/observability")
public class RagObservabilityController {

    private final RagObservabilityService ragObservabilityService;

    public RagObservabilityController(RagObservabilityService ragObservabilityService) {
        this.ragObservabilityService = ragObservabilityService;
    }

    @Operation(summary = "查询 RAG 可观测性指标")
    @GetMapping("/metrics")
    public ResponseEntity<RagObservabilityMetricsDTO> metrics(@CurrentUser String userId,
                                                              @RequestParam(name = "hours", required = false) Integer hours) {
        return ResponseEntity.ok(ragObservabilityService.getMetrics(userId, hours == null ? 24 : hours));
    }

    @Operation(summary = "查询 RAG 告警列表")
    @GetMapping("/alerts")
    public ResponseEntity<List<RagObservabilityAlertDTO>> alerts(@CurrentUser String userId,
                                                                 @RequestParam(name = "hours", required = false) Integer hours,
                                                                 @RequestParam(name = "baselineHours", required = false) Integer baselineHours) {
        return ResponseEntity.ok(ragObservabilityService.getAlerts(
                userId,
                hours == null ? 24 : hours,
                baselineHours == null ? 24 : baselineHours));
    }

    @Operation(summary = "查询 RAG 可观测性汇总")
    @GetMapping("/summary")
    public ResponseEntity<RagObservabilitySummaryDTO> summary(@CurrentUser String userId,
                                                              @RequestParam(name = "hours", required = false) Integer hours,
                                                              @RequestParam(name = "baselineHours", required = false) Integer baselineHours) {
        return ResponseEntity.ok(ragObservabilityService.getSummary(
                userId,
                hours == null ? 24 : hours,
                baselineHours == null ? 24 : baselineHours));
    }

    @Operation(summary = "派发 RAG 告警")
    @PostMapping("/alerts/dispatch")
    public ResponseEntity<RagAlertDispatchResultDTO> dispatch(@CurrentUser String userId,
                                                                @RequestParam(name = "hours", required = false) Integer hours,
                                                                @RequestParam(name = "baselineHours", required = false) Integer baselineHours,
                                                                @RequestParam(name = "force", required = false) Boolean force) {
        return ResponseEntity.ok(ragObservabilityService.dispatchAlerts(
                userId,
                hours == null ? 24 : hours,
                baselineHours == null ? 24 : baselineHours,
                force != null && force));
    }
}
