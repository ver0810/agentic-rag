package com.agenticrag.knowledge.pipeline;

import com.agenticrag.infra.ai.port.storage.DocumentStoragePort;
import com.agenticrag.rag.parser.DocumentParserFactory;
import com.agenticrag.rag.parser.StructuredParseResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.io.InputStream;

/**
 * 流水线节点：解析文档，生成结构化解析结果。
 */
@Slf4j
@Component
@Order(2)
public class ParseDocumentNode implements IngestionPipelineNode {

    private final DocumentStoragePort documentStoragePort;
    private final DocumentParserFactory documentParserFactory;

    public ParseDocumentNode(DocumentStoragePort documentStoragePort,
                             DocumentParserFactory documentParserFactory) {
        this.documentStoragePort = documentStoragePort;
        this.documentParserFactory = documentParserFactory;
    }

    @Override
    public String name() {
        return "parse";
    }

    @Override
    public void execute(IngestionPipelineContext context) {
        var doc = context.getDocument();
        try (InputStream fileStream = documentStoragePort.load(doc.getFileUrl())) {
            var parser = documentParserFactory.getParser(doc.getFileType(), doc.getChunkStrategy());
            StructuredParseResult parseResult = parser.parseStructured(
                    fileStream, doc.getFileType(), doc.getChunkStrategy());
            context.setParseResult(parseResult);
            log.info("Document parsed: docId={}, segments={}, contentLength={}",
                    doc.getId(), parseResult.segments().size(), parseResult.asPlainText().length());
        } catch (Exception e) {
            throw new RuntimeException("Document parsing failed: " + e.getMessage(), e);
        }
    }
}
