package com.agenticrag.common;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;

/**
 * 会话 ID 生成器，基于 MyBatis-Plus 的 IdWorker 生成分布式唯一 ID。
 */
public class SessionIdGenerator {

    public static String generate() {
        return IdWorker.getIdStr();
    }

}
