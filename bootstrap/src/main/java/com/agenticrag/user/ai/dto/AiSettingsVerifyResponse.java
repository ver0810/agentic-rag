package com.agenticrag.user.ai.dto;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
public class AiSettingsVerifyResponse {

    private Boolean success;
    private String message;
    private String provider;
    private LocalDateTime verifiedAt;
    private List<AiProviderModelDTO> chatModels;
    private List<AiProviderModelDTO> embeddingModels;
}
