package com.agenticrag.knowledge.config;

import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class IngestionSchemaInitializer {

    private final JdbcTemplate jdbcTemplate;

    public IngestionSchemaInitializer(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @PostConstruct
    public void ensureIngestionSchema() {
        try {
            addColumnIfMissing("t_ingestion_task", "retry_count", "INTEGER DEFAULT 0");
            addColumnIfMissing("t_ingestion_task", "max_retries", "INTEGER DEFAULT 3");
            addColumnIfMissing("t_ingestion_task", "next_run_at", "TIMESTAMP");
            addColumnIfMissing("t_ingestion_task", "lease_owner", "VARCHAR(64)");
            addColumnIfMissing("t_ingestion_task", "lease_until", "TIMESTAMP");
            addColumnIfMissing("t_knowledge_base", "similarity_threshold", "DOUBLE PRECISION");
            addColumnIfMissing("t_knowledge_base", "vector_top_k", "INTEGER");
            addColumnIfMissing("t_knowledge_base", "keyword_top_k", "INTEGER");
            addColumnIfMissing("t_knowledge_base", "prompt_template", "TEXT");
            addColumnIfMissing("t_message", "metadata_json", "TEXT");
            addColumnIfMissing("t_message", "status", "VARCHAR(16) DEFAULT 'complete'");

            jdbcTemplate.execute("""
                    CREATE TABLE IF NOT EXISTS t_rag_feedback (
                        id VARCHAR(64) PRIMARY KEY,
                        trace_id VARCHAR(64),
                        kb_id VARCHAR(64),
                        user_id VARCHAR(64),
                        query TEXT,
                        answer TEXT,
                        rating INTEGER,
                        comment TEXT,
                        create_time TIMESTAMP,
                        update_time TIMESTAMP,
                        deleted INTEGER DEFAULT 0
                    )
                    """);
        } catch (Exception ex) {
            log.warn("Failed to initialize ingestion schema automatically: {}", ex.getMessage());
        }
    }

    private void addColumnIfMissing(String tableName, String columnName, String ddl) {
        Integer count = jdbcTemplate.queryForObject(
                """
                SELECT COUNT(*)
                FROM information_schema.columns
                WHERE table_schema = current_schema()
                  AND table_name = ?
                  AND column_name = ?
                """,
                Integer.class,
                tableName,
                columnName);
        if (count != null && count > 0) {
            return;
        }
        jdbcTemplate.execute("ALTER TABLE " + tableName + " ADD COLUMN " + columnName + " " + ddl);
    }
}
