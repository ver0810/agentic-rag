package com.agenticrag.user.controller;

import com.agenticrag.user.auth.CurrentUser;
import com.agenticrag.user.ai.dto.AiProviderOptionDTO;
import com.agenticrag.user.service.UserAiProviderConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * AI 供应商控制器，查询可用的 AI 供应商列表。
 * 主要端点：GET /ai/providers。
 */
@Tag(name = "AI 供应商", description = "查询可用的 AI 供应商列表")
@RestController
@RequestMapping("/ai/providers")
public class AiProviderController {

    private final UserAiProviderConfigService userAiProviderConfigService;

    public AiProviderController(UserAiProviderConfigService userAiProviderConfigService) {
        this.userAiProviderConfigService = userAiProviderConfigService;
    }

    @Operation(summary = "列出可用的 AI 供应商")
    @GetMapping
    public List<AiProviderOptionDTO> listProviders(@CurrentUser String userId) {
        return userAiProviderConfigService.listProviderOptions(userId);
    }
}
