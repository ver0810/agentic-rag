package com.agenticrag.knowledge.controller;

import com.agenticrag.infra.ai.model.AiRuntimeContext;
import com.agenticrag.rag.api.RagFacade;
import com.agenticrag.rag.api.RagQueryRequest;
import com.agenticrag.rag.query.RagQueryResult;
import com.agenticrag.knowledge.service.KnowledgeBaseService;
import com.agenticrag.user.auth.CurrentUser;
import com.agenticrag.user.service.UserAiProviderConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * RAG 查询控制器，执行检索增强生成（Retrieve-Augment-Generate）查询。
 * 主要端点：POST /api/rag/query。
 */
@Tag(name = "RAG 查询", description = "执行检索增强生成查询")
@RestController
@RequestMapping("/api/rag")
public class RagController {

    private final RagFacade ragFacade;
    private final KnowledgeBaseService knowledgeBaseService;
    private final UserAiProviderConfigService userAiProviderConfigService;

    public RagController(RagFacade ragFacade,
                         KnowledgeBaseService knowledgeBaseService,
                         UserAiProviderConfigService userAiProviderConfigService) {
        this.ragFacade = ragFacade;
        this.knowledgeBaseService = knowledgeBaseService;
        this.userAiProviderConfigService = userAiProviderConfigService;
    }

    @Operation(summary = "执行 RAG 查询")
    @PostMapping("/query")
    public ResponseEntity<RagQueryResult> query(@RequestBody Request request,
                                                @CurrentUser String userId) {
        knowledgeBaseService.getById(request.kbId(), userId);
        AiRuntimeContext context = userAiProviderConfigService.resolveRuntimeContext(userId);
        RagQueryResult result = ragFacade.query(new RagQueryRequest(
                request.query(),
                request.kbId(),
                userId,
                context,
                request.topK(),
                "standalone-" + request.kbId()));
        return ResponseEntity.ok(result);
    }

    public record Request(String query, String kbId, Integer topK) {}
}
