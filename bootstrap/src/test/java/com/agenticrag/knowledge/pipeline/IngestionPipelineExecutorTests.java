package com.agenticrag.knowledge.pipeline;

import com.agenticrag.knowledge.dao.entity.IngestionTaskEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeChunkEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeDocumentChunkLogEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeDocumentEntity;
import com.agenticrag.knowledge.dao.mapper.IngestionTaskMapper;
import com.agenticrag.knowledge.dao.mapper.KnowledgeDocumentChunkLogMapper;
import com.agenticrag.knowledge.dao.mapper.KnowledgeDocumentMapper;
import com.agenticrag.knowledge.service.IngestionTaskService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IngestionPipelineExecutorTests {

    @Mock
    private IngestionTaskService ingestionTaskService;
    @Mock
    private IngestionTaskMapper ingestionTaskMapper;
    @Mock
    private KnowledgeDocumentMapper knowledgeDocumentMapper;
    @Mock
    private KnowledgeDocumentChunkLogMapper knowledgeDocumentChunkLogMapper;

    @Test
    void runsAllNodesInOrderAndFinalizesSuccessfully() {
        KnowledgeDocumentEntity doc = new KnowledgeDocumentEntity();
        doc.setId("doc-1");
        doc.setKbId("kb-1");
        KnowledgeDocumentChunkLogEntity log = new KnowledgeDocumentChunkLogEntity();
        log.setDocId("doc-1");

        IngestionPipelineNode first = mockNode("first", ctx -> {
            ctx.setDocument(doc);
            ctx.setProcessLog(log);
        });
        IngestionPipelineNode second = mockNode("second", ctx -> ctx.setSavedChunks(List.of(new KnowledgeChunkEntity())));

        IngestionPipelineExecutor executor = new IngestionPipelineExecutor(
                List.of(first, second), ingestionTaskService, ingestionTaskMapper,
                knowledgeDocumentMapper, knowledgeDocumentChunkLogMapper);

        IngestionTaskEntity task = new IngestionTaskEntity();
        task.setId("task-1");
        task.setPipelineId("knowledge-default");
        when(ingestionTaskMapper.selectById("task-1")).thenReturn(task);

        when(ingestionTaskService.startTaskNode(any(), eq("first"), eq(0), anyString())).thenReturn("n1");
        when(ingestionTaskService.startTaskNode(any(), eq("second"), eq(1), anyString())).thenReturn("n2");

        executor.run("doc-1", "task-1");

        InOrder inOrder = inOrder(first, second, ingestionTaskService);
        inOrder.verify(ingestionTaskService).startTaskNode(any(), eq("first"), eq(0), anyString());
        inOrder.verify(first).execute(any(IngestionPipelineContext.class));
        inOrder.verify(ingestionTaskService).completeTaskNode(eq("task-1"), eq("n1"), anyString(), any(), anyLong());
        inOrder.verify(ingestionTaskService).startTaskNode(any(), eq("second"), eq(1), anyString());
        inOrder.verify(second).execute(any(IngestionPipelineContext.class));
        inOrder.verify(ingestionTaskService).completeTaskNode(eq("task-1"), eq("n2"), anyString(), any(), anyLong());

        verify(knowledgeDocumentMapper).updateById(doc);
        assertThat(doc.getStatus()).isEqualTo("success");
        ArgumentCaptor<KnowledgeDocumentChunkLogEntity> logCaptor = ArgumentCaptor.forClass(KnowledgeDocumentChunkLogEntity.class);
        verify(knowledgeDocumentChunkLogMapper).updateById(logCaptor.capture());
        assertThat(logCaptor.getValue().getStatus()).isEqualTo("success");
        assertThat(logCaptor.getValue().getChunkCount()).isEqualTo(1);
    }

    @Test
    void stopsAtFailingNodeAndFinalizesFailure() {
        KnowledgeDocumentEntity doc = new KnowledgeDocumentEntity();
        doc.setId("doc-1");
        doc.setKbId("kb-1");
        KnowledgeDocumentChunkLogEntity log = new KnowledgeDocumentChunkLogEntity();
        log.setDocId("doc-1");

        IngestionPipelineNode first = mockNode("first", ctx -> {
            ctx.setDocument(doc);
            ctx.setProcessLog(log);
        });
        IngestionPipelineNode second = mockNode("second", ctx -> {
            throw new RuntimeException("chunk failed");
        });

        IngestionPipelineExecutor executor = new IngestionPipelineExecutor(
                List.of(first, second), ingestionTaskService, ingestionTaskMapper,
                knowledgeDocumentMapper, knowledgeDocumentChunkLogMapper);

        IngestionTaskEntity task = new IngestionTaskEntity();
        task.setId("task-1");
        task.setPipelineId("knowledge-default");
        when(ingestionTaskMapper.selectById("task-1")).thenReturn(task);

        when(ingestionTaskService.startTaskNode(any(), eq("first"), eq(0), anyString())).thenReturn("n1");
        when(ingestionTaskService.startTaskNode(any(), eq("second"), eq(1), anyString())).thenReturn("n2");

        assertThatThrownBy(() -> executor.run("doc-1", "task-1"))
                .isInstanceOf(RuntimeException.class)
                .hasMessageContaining("chunk failed");

        verify(first).execute(any(IngestionPipelineContext.class));
        verify(ingestionTaskService).completeTaskNode(eq("task-1"), eq("n1"), anyString(), any(), anyLong());
        verify(second).execute(any(IngestionPipelineContext.class));
        verify(ingestionTaskService).failTaskNode(eq("task-1"), eq("n2"), eq("chunk failed"), any(), anyLong());

        verify(knowledgeDocumentMapper, times(1)).updateById(doc);
        assertThat(doc.getStatus()).isEqualTo("failed");
        ArgumentCaptor<KnowledgeDocumentChunkLogEntity> logCaptor = ArgumentCaptor.forClass(KnowledgeDocumentChunkLogEntity.class);
        verify(knowledgeDocumentChunkLogMapper).updateById(logCaptor.capture());
        assertThat(logCaptor.getValue().getStatus()).isEqualTo("failed");
        assertThat(logCaptor.getValue().getErrorMessage()).contains("chunk failed");
    }

    @Test
    void skipsTaskNodeTrackingWhenTaskIdIsNull() {
        KnowledgeDocumentEntity doc = new KnowledgeDocumentEntity();
        doc.setId("doc-1");
        doc.setKbId("kb-1");
        KnowledgeDocumentChunkLogEntity log = new KnowledgeDocumentChunkLogEntity();
        log.setDocId("doc-1");

        IngestionPipelineNode node = mockNode("only", ctx -> {
            ctx.setDocument(doc);
            ctx.setProcessLog(log);
        });

        IngestionPipelineExecutor executor = new IngestionPipelineExecutor(
                List.of(node), ingestionTaskService, ingestionTaskMapper,
                knowledgeDocumentMapper, knowledgeDocumentChunkLogMapper);

        executor.run("doc-1", null);

        verify(node).execute(any(IngestionPipelineContext.class));
        verify(ingestionTaskService, never()).startTaskNode(any(), anyString(), anyInt(), anyString());
        verify(ingestionTaskService, never()).completeTaskNode(any(), any(), anyString(), any(), anyLong());
        verify(ingestionTaskService, never()).failTaskNode(any(), any(), anyString(), any(), anyLong());
    }

    private IngestionPipelineNode mockNode(String name, Consumer<IngestionPipelineContext> action) {
        IngestionPipelineNode node = mock(IngestionPipelineNode.class);
        when(node.name()).thenReturn(name);
        doAnswer(invocation -> {
            action.accept(invocation.getArgument(0));
            return null;
        }).when(node).execute(any(IngestionPipelineContext.class));
        return node;
    }
}
