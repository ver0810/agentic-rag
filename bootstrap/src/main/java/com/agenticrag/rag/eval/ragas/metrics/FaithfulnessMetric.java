package com.agenticrag.rag.eval.ragas.metrics;

import com.agenticrag.infra.ai.model.AiChatScene;
import com.agenticrag.infra.ai.model.AiRuntimeContext;
import com.agenticrag.infra.ai.service.AiChatService;
import com.agenticrag.rag.eval.ragas.prompt.RagasPrompts;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 忠实度指标，评估生成的答案是否完全基于检索到的上下文，不包含幻觉信息。
 */
@Slf4j
@Component
public class FaithfulnessMetric {

    private static final Pattern SCORE_PATTERN = Pattern.compile("分数[：:][\\s]*([0-9.]+)");
    private static final Pattern JSON_SCORE_PATTERN = Pattern.compile("\"score\"\\s*:\\s*([0-9.]+)");
    private final AiChatService aiChatService;

    public FaithfulnessMetric(AiChatService aiChatService) {
        this.aiChatService = aiChatService;
    }

    public double calculate(String question, String answer, List<String> contexts, AiRuntimeContext context, String userId) {
        if (!StringUtils.hasText(answer) || contexts.isEmpty()) {
            return 0.0;
        }

        String contextStr = String.join("\n---\n", contexts);
        String prompt = String.format(RagasPrompts.FAITHFULNESS_PROMPT, contextStr, question, answer);

        try {
            // 使用唯一的 conversationId 以确保评测的无状态性，避免历史上下文干扰
            String conversationId = "eval:faithfulness:" + java.util.UUID.randomUUID().toString().substring(0, 8);
            String response = aiChatService.call(
                    AiChatScene.EVALUATION,
                    prompt,
                    context,
                    conversationId,
                    userId);

            return parseScore(response);
        } catch (Exception e) {
            log.error("Faithfulness metric calculation failed: {}", e.getMessage());
            return -1.0;
        }
    }

    private double parseScore(String response) {
        if (!StringUtils.hasText(response)) {
            return -1.0;
        }
        // Try JSON format first
        Matcher jsonMatcher = JSON_SCORE_PATTERN.matcher(response);
        if (jsonMatcher.find()) {
            try {
                double score = Double.parseDouble(jsonMatcher.group(1));
                return Math.max(0.0, Math.min(1.0, score));
            } catch (NumberFormatException ignored) {}
        }
        // Fall back to legacy Chinese format
        Matcher matcher = SCORE_PATTERN.matcher(response);
        if (matcher.find()) {
            try {
                double score = Double.parseDouble(matcher.group(1));
                return Math.max(0.0, Math.min(1.0, score));
            } catch (NumberFormatException ignored) {
            }
        }
        return -1.0;
    }
}
