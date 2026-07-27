package com.agenticrag.knowledge.controller;

import com.agenticrag.infra.ai.port.storage.DocumentStoragePort;
import com.agenticrag.knowledge.dao.entity.KnowledgeBaseEntity;
import com.agenticrag.knowledge.dao.entity.KnowledgeDocumentEntity;
import com.agenticrag.knowledge.dto.DocumentStructurePreviewDTO;
import com.agenticrag.knowledge.dto.IngestionTaskDTO;
import com.agenticrag.knowledge.service.IngestionTaskService;
import com.agenticrag.knowledge.service.KnowledgeBaseService;
import com.agenticrag.user.auth.CurrentUser;
import com.agenticrag.common.SessionIdGenerator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * 知识库控制器，管理知识库及其文档的增删改查和文档处理。
 * 主要端点：POST /api/knowledge-base、GET /api/knowledge-base、
 * DELETE /api/knowledge-base/{id}、POST /api/knowledge-base/{kbId}/documents、
 * GET /api/knowledge-base/{kbId}/documents、POST /documents/{docId}/process、
 * GET /documents/{docId}/structure-preview。
 */
@RestController
@RequestMapping("/api/knowledge-base")
@SecurityRequirement(name = "BearerAuth")
@Tag(name = "知识库管理", description = "知识库、文档上传与处理任务")
public class KnowledgeBaseController {

    private final KnowledgeBaseService knowledgeBaseService;
    private final DocumentStoragePort documentStoragePort;
    private final IngestionTaskService ingestionTaskService;

    public KnowledgeBaseController(KnowledgeBaseService knowledgeBaseService,
                                   DocumentStoragePort documentStoragePort,
                                   IngestionTaskService ingestionTaskService) {
        this.knowledgeBaseService = knowledgeBaseService;
        this.documentStoragePort = documentStoragePort;
        this.ingestionTaskService = ingestionTaskService;
    }

    @Operation(summary = "创建知识库")
    @ApiResponse(responseCode = "200", description = "返回创建成功的知识库")
    @PostMapping
    public ResponseEntity<KnowledgeBaseEntity> create(@RequestBody KnowledgeBaseEntity knowledgeBase,
                                                      @CurrentUser String userId) {
        knowledgeBase.setCreatedBy(userId);
        knowledgeBase.setCollectionName("kb_" + SessionIdGenerator.generate());
        if (knowledgeBase.getEmbeddingModel() == null || knowledgeBase.getEmbeddingModel().isBlank()) {
            knowledgeBase.setEmbeddingModel("text-embedding-3-small");
        }
        return ResponseEntity.ok(knowledgeBaseService.create(knowledgeBase));
    }

    @Operation(summary = "列出当前用户的知识库")
    @ApiResponse(responseCode = "200", description = "返回知识库列表")
    @GetMapping
    public ResponseEntity<List<KnowledgeBaseEntity>> list(@CurrentUser String userId) {
        return ResponseEntity.ok(knowledgeBaseService.list(userId));
    }

    @Operation(summary = "获取知识库详情")
    @ApiResponse(responseCode = "200", description = "返回知识库详情")
    @GetMapping("/{id}")
    public ResponseEntity<KnowledgeBaseEntity> getById(@PathVariable @Parameter(description = "知识库 ID") String id,
                                                       @CurrentUser String userId) {
        return ResponseEntity.ok(knowledgeBaseService.getById(id, userId));
    }

    @Operation(summary = "删除知识库")
    @ApiResponse(responseCode = "200", description = "删除成功")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable @Parameter(description = "知识库 ID") String id,
                                       @CurrentUser String userId) {
        knowledgeBaseService.delete(id, userId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "上传文档到知识库")
    @ApiResponse(responseCode = "200", description = "返回上传的文档记录")
    @PostMapping("/{kbId}/documents")
    public ResponseEntity<KnowledgeDocumentEntity> uploadDocument(
            @PathVariable @Parameter(description = "知识库 ID") String kbId,
            @RequestParam("file") @Parameter(description = "文档文件") MultipartFile file,
            @CurrentUser String userId) throws IOException {

        String fileName = file.getOriginalFilename();
        String fileType = getFileExtension(fileName);
        long fileSize = file.getSize();

        String storagePath = "knowledge/" + kbId + "/" + SessionIdGenerator.generate() + "." + fileType;
        documentStoragePort.store(file.getInputStream(), storagePath, file.getContentType());

        return ResponseEntity.ok(knowledgeBaseService.uploadDocument(kbId, fileName, fileType, fileSize, storagePath, userId));
    }

    @Operation(summary = "列出知识库下的文档")
    @ApiResponse(responseCode = "200", description = "返回文档列表")
    @GetMapping("/{kbId}/documents")
    public ResponseEntity<List<KnowledgeDocumentEntity>> listDocuments(@PathVariable @Parameter(description = "知识库 ID") String kbId,
                                                                         @CurrentUser String userId) {
        return ResponseEntity.ok(knowledgeBaseService.listDocuments(kbId, userId));
    }

    @Operation(summary = "删除文档")
    @ApiResponse(responseCode = "200", description = "删除成功")
    @DeleteMapping("/documents/{docId}")
    public ResponseEntity<Void> deleteDocument(@PathVariable @Parameter(description = "文档 ID") String docId,
                                               @CurrentUser String userId) {
        knowledgeBaseService.deleteDocument(docId, userId);
        return ResponseEntity.ok().build();
    }

    @Operation(summary = "触发文档处理任务")
    @ApiResponse(responseCode = "202", description = "任务已排队，返回任务 ID")
    @PostMapping("/documents/{docId}/process")
    public ResponseEntity<Map<String, String>> processDocument(@PathVariable @Parameter(description = "文档 ID") String docId,
                                                               @CurrentUser String userId) {
        String taskId = knowledgeBaseService.enqueueProcessDocument(docId, userId);
        return ResponseEntity.accepted().body(Map.of(
                "message", "Document processing queued",
                "taskId", taskId));
    }

    @Operation(summary = "查询文档处理任务")
    @ApiResponse(responseCode = "200", description = "返回任务列表")
    @GetMapping("/documents/{docId}/tasks")
    public ResponseEntity<List<IngestionTaskDTO>> listDocumentTasks(@PathVariable @Parameter(description = "文档 ID") String docId,
                                                                      @CurrentUser String userId) {
        return ResponseEntity.ok(ingestionTaskService.listDocumentTasks(docId, userId));
    }

    @Operation(summary = "预览文档结构")
    @ApiResponse(responseCode = "200", description = "返回文档结构预览")
    @GetMapping("/documents/{docId}/structure-preview")
    public ResponseEntity<DocumentStructurePreviewDTO> previewDocumentStructure(
            @PathVariable @Parameter(description = "文档 ID") String docId,
            @RequestParam(value = "strategy", required = false) @Parameter(description = "解析策略") String strategy,
            @RequestParam(value = "maxSegments", required = false) @Parameter(description = "最大段落数") Integer maxSegments,
            @RequestParam(value = "maxPages", required = false) @Parameter(description = "最大页数") Integer maxPages,
            @RequestParam(value = "maxChunks", required = false) @Parameter(description = "最大分块数") Integer maxChunks,
            @CurrentUser String userId) {
        return ResponseEntity.ok(knowledgeBaseService.previewDocumentStructure(
                docId,
                userId,
                strategy,
                maxSegments,
                maxPages,
                maxChunks));
    }

    private String getFileExtension(String fileName) {
        if (fileName == null || !fileName.contains(".")) {
            return "";
        }
        return fileName.substring(fileName.lastIndexOf(".") + 1).toLowerCase();
    }
}
