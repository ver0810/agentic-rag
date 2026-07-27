package com.agenticrag.feedback;

import com.agenticrag.user.auth.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 反馈控制器，收集用户对 RAG 回答的反馈意见。
 * 主要端点：POST /api/rag/feedback（提交反馈）、
 * GET /api/rag/feedback（查询反馈列表）、GET /api/rag/feedback/summary。
 */
@Tag(name = "RAG 反馈", description = "提交与查询用户对 RAG 回答的反馈")
@RestController
@RequestMapping("/api/rag/feedback")
public class FeedbackController {

    private final FeedbackService feedbackService;

    public FeedbackController(FeedbackService feedbackService) {
        this.feedbackService = feedbackService;
    }

    @Operation(summary = "提交反馈")
    @PostMapping
    public ResponseEntity<FeedbackEntity> submit(@RequestBody FeedbackRequest request,
                                                  @CurrentUser String userId) {
        return ResponseEntity.ok(feedbackService.submit(request, userId));
    }

    @Operation(summary = "查询反馈列表")
    @GetMapping
    public ResponseEntity<List<FeedbackEntity>> list(
            @RequestParam(required = false) String kbId,
            @RequestParam(required = false) Integer limit,
            @CurrentUser String userId) {
        return ResponseEntity.ok(feedbackService.list(kbId, limit, userId));
    }

    @Operation(summary = "获取反馈汇总")
    @GetMapping("/summary")
    public ResponseEntity<FeedbackService.FeedbackSummaryDTO> summary(
            @RequestParam(required = false) String kbId,
            @CurrentUser String userId) {
        return ResponseEntity.ok(feedbackService.getSummary(kbId, userId));
    }
}
