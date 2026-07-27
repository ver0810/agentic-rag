package com.agenticrag.user.ai.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class AiProviderOptionDTO {

    private String provider;
    private String displayName;
    private Boolean configured;
    private Boolean verified;
    private Boolean enabled;

    public AiProviderOptionDTO(String provider, String displayName) {
        this.provider = provider;
        this.displayName = displayName;
    }
}
