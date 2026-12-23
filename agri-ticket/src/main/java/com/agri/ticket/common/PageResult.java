package com.agri.ticket.common;

import com.baomidou.mybatisplus.core.metadata.IPage;

import java.util.List;
import java.util.function.Function;

public record PageResult<T>(List<T> records, long total, long current, long size, long pages) {

    public static <T> PageResult<T> of(IPage<T> page) {
        return new PageResult<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize(), page.getPages());
    }

    public static <S, T> PageResult<T> of(IPage<S> page, Function<S, T> converter) {
        return new PageResult<>(page.getRecords().stream().map(converter).toList(),
                page.getTotal(), page.getCurrent(), page.getSize(), page.getPages());
    }
}
