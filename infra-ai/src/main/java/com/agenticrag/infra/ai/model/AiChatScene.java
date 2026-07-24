package com.agenticrag.infra.ai.model;

/**
 * AI 聊天场景枚举，定义通用对话、RAG 问答、评测、摘要、标题生成等场景
 */
public enum AiChatScene {
    GENERAL("general"),
    RAG_QA("rag_qa"),
    EVALUATION("evaluation"),
    SUMMARY("summary"),
    TITLE_GENERATION("title_generation");

    private final String code;

    AiChatScene(String code) {
        this.code = code;
    }

    public String code() {
        return code;
    }

    public static AiChatScene fromCode(String code) {
        if (code == null || code.isBlank()) {
            return GENERAL;
        }
        for (AiChatScene scene : values()) {
            if (scene.code.equalsIgnoreCase(code)) {
                return scene;
            }
        }
        throw new IllegalArgumentException("Unsupported ai chat scene: " + code);
    }
}
