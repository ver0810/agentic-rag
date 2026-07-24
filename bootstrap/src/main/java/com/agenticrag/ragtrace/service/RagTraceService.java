package com.agenticrag.ragtrace.service;

import com.agenticrag.rag.query.RagTraceRecorder;
import com.agenticrag.ragtrace.dto.RagTraceRunDTO;

import java.util.List;

/**
 * RAG 调用链跟踪服务接口，继承 RagTraceRecorder 并提供调用链列表查询和详情查询能力。
 */
public interface RagTraceService extends RagTraceRecorder {

    List<RagTraceRunDTO> listRuns(String userId, int limit);

    RagTraceRunDTO getRun(String userId, String traceId);
}
