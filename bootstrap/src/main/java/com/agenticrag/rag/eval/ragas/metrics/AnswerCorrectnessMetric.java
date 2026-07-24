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
 * 答案正确性指标，评估生成答案与标准答案在事实层面的一致性。
 */
@Slf4j
@Component
public class AnswerCorrectnessMetric {

    private static final Pattern SCORE_PATTERN = Pattern.compile("分数[：:][\\s]*([0-9.]+)");
    private static final Pattern JSON_SCORE_PATTERN = Pattern.compile("\"score\"\\s*:\\s*([0-9.]+)");
    private final AiChatService aiChatService;

    public AnswerCorrectnessMetric(AiChatService aiChatService) {
        this.aiChatService = aiChatService;
    }

    public double calculate(String question, String answer, String groundTruth, AiRuntimeContext context, String userId) {
        if (!StringUtils.hasText(answer) || !StringUtils.hasText(groundTruth)) {
            return 0.0;
        }

        String prompt = String.format(RagasPrompts.ANSWER_CORRECTNESS_PROMPT, question, answer, groundTruth);

        try {
            // 使用唯一的 conversationId 以确保评测的无状态性
            String conversationId = "eval:answer_correctness:" + java.util.UUID.randomUUID().toString().substring(0, 8);
            String response = aiChatService.call(
                    AiChatScene.EVALUATION,
                    prompt,
                    context,
                    conversationId,
                    userId);

            return parseScore(response);
        } catch (Exception e) {
            log.error("Answer correctness metric calculation failed: {}", e.getMessage());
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
