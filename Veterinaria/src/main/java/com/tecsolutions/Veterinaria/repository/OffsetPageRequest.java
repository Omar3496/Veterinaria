package com.tecsolutions.Veterinaria.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/**
 * Pageable backed by an explicit SQL offset and limit so arbitrary skip/limit
 * parameters map directly to SQL OFFSET/LIMIT queries.
 */
public class OffsetPageRequest implements Pageable {

    private final long offset;
    private final int limit;
    private final Sort sort;

    private OffsetPageRequest(long offset, int limit, Sort sort) {
        this.offset = Math.max(0L, offset);
        this.limit = limit > 0 ? limit : 100;
        this.sort = sort != null ? sort : Sort.unsorted();
    }

    public static OffsetPageRequest of(int skip, int limit) {
        return new OffsetPageRequest(skip, limit, Sort.unsorted());
    }

    public static OffsetPageRequest of(int skip, int limit, Sort sort) {
        return new OffsetPageRequest(skip, limit, sort);
    }

    @Override
    public int getPageNumber() {
        return (int) (offset / limit);
    }

    @Override
    public int getPageSize() {
        return limit;
    }

    @Override
    public long getOffset() {
        return offset;
    }

    @Override
    public Sort getSort() {
        return sort;
    }

    @Override
    public Pageable next() {
        return new OffsetPageRequest(offset + limit, limit, sort);
    }

    @Override
    public Pageable previousOrFirst() {
        return hasPrevious() ? new OffsetPageRequest(Math.max(0L, offset - limit), limit, sort) : first();
    }

    @Override
    public Pageable first() {
        return new OffsetPageRequest(0L, limit, sort);
    }

    @Override
    public Pageable withPage(int pageNumber) {
        return new OffsetPageRequest((long) pageNumber * limit, limit, sort);
    }

    @Override
    public boolean hasPrevious() {
        return offset > 0;
    }
}
