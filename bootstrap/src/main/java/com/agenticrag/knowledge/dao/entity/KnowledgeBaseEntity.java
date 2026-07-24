package com.agenticrag.knowledge.dao.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 知识库实体，映射 t_knowledge_base 表
 */
@Data
@TableName("t_knowledge_base")
public class KnowledgeBaseEntity {
    @TableId(type = IdType.ASSIGN_ID)
    private String id;
    private String name;
    private String embeddingModel;
    private String collectionName;
    private Double similarityThreshold;
    private Integer vectorTopK;
    private Integer keywordTopK;
    private String promptTemplate;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
    private Integer deleted;
}
