package com.agenticrag.user.service;

import com.agenticrag.infra.ai.model.AiRuntimeContext;
import com.agenticrag.user.ai.dto.AiConfiguredModelOptionDTO;
import com.agenticrag.user.ai.dto.AiProviderOptionDTO;
import com.agenticrag.user.ai.dto.AiModelSwitchRequest;
import com.agenticrag.user.ai.dto.AiSettingsDTO;
import com.agenticrag.user.ai.dto.AiSettingsSaveRequest;
import com.agenticrag.user.ai.dto.AiSettingsVerifyRequest;
import com.agenticrag.user.ai.dto.AiSettingsVerifyResponse;
import java.util.List;

/**
 * 用户 AI 提供商配置服务接口，管理 API Key、模型选择、配置校验与运行时上下文解析。
 */
public interface UserAiProviderConfigService {

    List<AiProviderOptionDTO> listProviderOptions(String userId);

    List<AiConfiguredModelOptionDTO> listConfiguredModels(String userId);

    AiSettingsDTO getCurrentSettings(String userId);

    AiSettingsVerifyResponse verifySettings(String userId, AiSettingsVerifyRequest request);

    void saveSettings(String userId, AiSettingsSaveRequest request);

    void clearSettings(String userId);

    void switchModel(String userId, AiModelSwitchRequest request);

    AiRuntimeContext resolveRuntimeContext(String userId);
}
