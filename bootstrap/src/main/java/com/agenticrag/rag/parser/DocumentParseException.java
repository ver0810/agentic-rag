package com.agenticrag.rag.parser;

/**
 * 文档解析异常，在文档解析过程中出现错误时抛出。
 */
public class DocumentParseException extends RuntimeException {

    public DocumentParseException(String message) {
        super(message);
    }

    public DocumentParseException(String message, Throwable cause) {
        super(message, cause);
    }
}
