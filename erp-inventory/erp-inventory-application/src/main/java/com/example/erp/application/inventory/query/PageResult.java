package com.example.erp.application.inventory.query;

import java.util.List;

/**
 * 应用层分页结果，避免 Application 层直接暴露 MyBatis-Plus 的 Page/IPage。
 */
public record PageResult<T>(
        List<T> records,
        long total,
        long current,
        long size
) {
}
