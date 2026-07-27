package com.agenticrag.user.ai.dto;

import lombok.Data;

@Data
public class AiConfiguredModelOptionDTO {

    private String provider;
    private String providerName;
    private String chatModel;
    private String embeddingModel;
    private Boolean active;
    private Boolean verified;
    private Boolean recommended;
}
