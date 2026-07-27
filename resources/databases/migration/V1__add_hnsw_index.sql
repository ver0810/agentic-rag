-- Migration: add HNSW index on t_knowledge_vector.embedding for approximate nearest neighbor search.
-- Run this manually if the database was initialized before the HNSW index was added to scheme.sql.
CREATE INDEX IF NOT EXISTS idx_kv_embedding_hnsw
    ON t_knowledge_vector USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64);
