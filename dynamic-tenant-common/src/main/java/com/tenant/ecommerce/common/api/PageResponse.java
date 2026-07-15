package com.tenant.ecommerce.common.api;

import lombok.Data;

import java.util.Collections;
import java.util.List;

@Data
public class PageResponse<T> {

    private long total;
    private int pageNum;
    private int pageSize;
    private int pages;
    private List<T> list;

    public PageResponse() {
        this.list = Collections.emptyList();
    }

    public PageResponse(long total, int pageNum, int pageSize, List<T> list) {
        this.total = total;
        this.pageNum = pageNum;
        this.pageSize = pageSize;
        this.pages = pageSize > 0 ? (int) Math.ceil((double) total / pageSize) : 0;
        this.list = list != null ? list : Collections.emptyList();
    }

    public static <T> PageResponse<T> of(long total, int pageNum, int pageSize, List<T> list) {
        return new PageResponse<>(total, pageNum, pageSize, list);
    }

    public static <T> PageResponse<T> empty() {
        return new PageResponse<>(0, 1, 10, Collections.emptyList());
    }
}
