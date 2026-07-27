package com.agenticrag.user.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiProviderModelDTO {

    private String modelCode;
    private String displayName;
    private String modelType;
    private Boolean recommended;
}
