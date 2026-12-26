package com.rideapp.trip.service;

import com.rideapp.trip.config.PagingProperties;
import com.rideapp.trip.exception.ApiException;
import com.rideapp.trip.model.PageResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;

import java.util.List;

/** Turns ?page&size into a PageRequest (defaults and cap from app.paging) and a Page into a PageResponse. */
@Component
@RequiredArgsConstructor
public class Paging {

    private final PagingProperties properties;

    public PageRequest request(Integer page, Integer size, Sort sort) {
        int p = page == null ? 0 : page;
        int s = size == null ? properties.defaultSize() : size;
        if (p < 0 || s < 1) {
            throw ApiException.badRequest("page must be 0 or more and size 1 or more");
        }
        return PageRequest.of(p, Math.min(s, properties.maxSize()), sort);
    }

    public static <T> PageResponse<T> response(Page<?> page, List<T> rows) {
        return new PageResponse<>(rows, page.getNumber(), page.getSize(), page.getTotalElements(),
                page.getTotalPages());
    }
}
