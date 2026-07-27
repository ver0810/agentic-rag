package com.agenticrag.infrastructure.embedding.controller;

import com.agenticrag.infra.ai.api.embedding.AiEmbeddingFacade;
import com.agenticrag.infra.ai.api.embedding.EmbeddingRequest;
import com.agenticrag.infra.ai.model.AiRuntimeContext;
import com.agenticrag.user.auth.CurrentUser;
import com.agenticrag.user.service.UserAiProviderConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 向量嵌入控制器，将文本转为向量表示。
 * 主要端点：POST /embedding。
 */
@Tag(name = "向量嵌入", description = "将文本转为向量表示")
@RestController
@RequestMapping("/embedding")
public class EmbeddingController {

    private final AiEmbeddingFacade aiEmbeddingFacade;
    private final UserAiProviderConfigService userAiProviderConfigService;

    public EmbeddingController(AiEmbeddingFacade aiEmbeddingFacade,
                               UserAiProviderConfigService userAiProviderConfigService) {
        this.aiEmbeddingFacade = aiEmbeddingFacade;
        this.userAiProviderConfigService = userAiProviderConfigService;
    }

    @Operation(summary = "文本嵌入")
    @PostMapping
    public float[] embed(@RequestParam(name = "text") String text,
                         @CurrentUser String userId) {
        AiRuntimeContext context = userAiProviderConfigService.resolveRuntimeContext(userId);
        return aiEmbeddingFacade.embed(new EmbeddingRequest(text, context)).vector();
    }
}
