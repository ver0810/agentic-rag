package com.agenticrag.rag.parser;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * 纯文本文档解析器，直接将文件内容按 UTF-8 读取为字符串。
 */
@Component
public class TxtDocumentParser implements DocumentParser {

    @Override
    public String parse(InputStream inputStream, String fileExtension) {
        try {
            return new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new DocumentParseException("Failed to parse TXT document", e);
        }
    }

    @Override
    public boolean supports(String fileExtension) {
        return "txt".equalsIgnoreCase(fileExtension) || "text".equalsIgnoreCase(fileExtension);
    }
}
