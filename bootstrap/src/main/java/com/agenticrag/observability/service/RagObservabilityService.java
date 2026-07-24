package com.agenticrag.observability.service;

import com.agenticrag.observability.dto.RagObservabilityAlertDTO;
import com.agenticrag.observability.dto.RagAlertDispatchResultDTO;
import com.agenticrag.observability.dto.RagObservabilityMetricsDTO;
import com.agenticrag.observability.dto.RagObservabilitySummaryDTO;

import java.util.List;

/**
 * RAG 可观测性服务接口，提供指标查询、告警生成、摘要及告警分发功能。
 */
public interface RagObservabilityService {

    RagObservabilityMetricsDTO getMetrics(String userId, int hours);

    List<RagObservabilityAlertDTO> getAlerts(String userId, int hours, int baselineHours);

    RagObservabilitySummaryDTO getSummary(String userId, int hours, int baselineHours);

    RagAlertDispatchResultDTO dispatchAlerts(String userId, int hours, int baselineHours, boolean forceDispatch);

    List<RagAlertDispatchResultDTO> dispatchAlertsForActiveUsers(int hours, int baselineHours, boolean forceDispatch);
}
