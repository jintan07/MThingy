package com.hackerrank.sample.domain.model;

public class PageRequest {

    private final String filter;
    private final int page;
    private final int size;

    public PageRequest(String filter, int page, int size) {
        if (page < 0) throw new IllegalArgumentException("page must be >= 0");
        if (size < 1 || size > 100) throw new IllegalArgumentException("size must be 1-100");
        this.filter = filter;
        this.page = page;
        this.size = size;
    }

    public String getFilter() { return filter; }
    public int getPage() { return page; }
    public int getSize() { return size; }
}
