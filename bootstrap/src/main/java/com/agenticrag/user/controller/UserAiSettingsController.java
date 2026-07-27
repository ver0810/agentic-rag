package com.agenticrag.user.controller;

import com.agenticrag.user.auth.CurrentUser;
import com.agenticrag.user.ai.dto.AiConfiguredModelOptionDTO;
import com.agenticrag.user.ai.dto.AiModelSwitchRequest;
import com.agenticrag.user.ai.dto.AiSettingsDTO;
import com.agenticrag.user.ai.dto.AiSettingsSaveRequest;
import com.agenticrag.user.ai.dto.AiSettingsVerifyRequest;
import com.agenticrag.user.ai.dto.AiSettingsVerifyResponse;
import com.agenticrag.user.service.UserAiProviderConfigService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import java.util.List;

/**
 * 用户 AI 设置控制器，管理用户级 AI 模型配置。
 * 主要端点：GET /user/ai-settings、GET /user/ai-settings/options、
 * POST /user/ai-settings/save、POST /user/ai-settings/switch、
 * POST /user/ai-settings/verify、DELETE /user/ai-settings。
 */
@Tag(name = "用户 AI 设置", description = "管理用户级 AI 模型配置")
@RestController
@RequestMapping("/user/ai-settings")
public class UserAiSettingsController {

    private final UserAiProviderConfigService userAiProviderConfigService;

    public UserAiSettingsController(UserAiProviderConfigService userAiProviderConfigService) {
        this.userAiProviderConfigService = userAiProviderConfigService;
    }

    @Operation(summary = "获取当前 AI 设置")
    @GetMapping
    public AiSettingsDTO getSettings(@CurrentUser String userId) {
        return userAiProviderConfigService.getCurrentSettings(userId);
    }

    @Operation(summary = "列出已配置的模型选项")
    @GetMapping("/options")
    public List<AiConfiguredModelOptionDTO> listConfiguredModels(@CurrentUser String userId) {
        return userAiProviderConfigService.listConfiguredModels(userId);
    }

    @Operation(summary = "验证 AI 设置可用性")
    @PostMapping("/verify")
    public AiSettingsVerifyResponse verify(@CurrentUser String userId,
                                           @RequestBody AiSettingsVerifyRequest request) {
        return userAiProviderConfigService.verifySettings(userId, request);
    }

    @Operation(summary = "保存 AI 设置")
    @PostMapping("/save")
    public void save(@CurrentUser String userId,
                     @RequestBody AiSettingsSaveRequest request) {
        userAiProviderConfigService.saveSettings(userId, request);
    }

    @Operation(summary = "切换当前使用的 AI 模型")
    @PostMapping("/switch")
    public void switchModel(@CurrentUser String userId,
                            @RequestBody AiModelSwitchRequest request) {
        userAiProviderConfigService.switchModel(userId, request);
    }

    @Operation(summary = "清空用户 AI 设置")
    @DeleteMapping
    public void clear(@CurrentUser String userId) {
        userAiProviderConfigService.clearSettings(userId);
    }
}
