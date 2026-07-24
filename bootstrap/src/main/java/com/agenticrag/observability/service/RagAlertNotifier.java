package com.agenticrag.observability.service;

import com.agenticrag.observability.dto.RagAlertDispatchResultDTO;
import com.agenticrag.observability.dto.RagObservabilityAlertDTO;
import com.agenticrag.observability.dto.RagObservabilityMetricsDTO;

import java.util.List;

/**
 * RAG 告警通知器接口，定义将告警发送给用户的抽象方法。
 */
public interface RagAlertNotifier {

    RagAlertDispatchResultDTO notify(String userId,
                                     RagObservabilityMetricsDTO metrics,
                                     List<RagObservabilityAlertDTO> alerts,
                                     boolean forceDispatch);
}
