package com.agenticrag.user.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiProviderCatalog {

    private String provider;
    private String displayName;
    private String baseUrl;
    private String completionsPath;
    private String embeddingsPath;
    private String modelsPath;
    private String defaultChatModel;
    private String defaultEmbeddingModel;
    private List<AiProviderModelDTO> chatModels;
    private List<AiProviderModelDTO> embeddingModels;
}
