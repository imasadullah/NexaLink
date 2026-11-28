package com.nexalink.isp.common.api;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class PagingParametersTest {
    @Test
    void acceptsBoundsAndWhitelistedSort() {
        PagingParameters paging = PagingParameters.of(0, 100, "createdAt,desc", Set.of("createdAt"));
        assertEquals(0, paging.page());
        assertEquals(100, paging.size());
        assertEquals("createdAt", paging.sortField());
        assertEquals(PagingParameters.Direction.DESC, paging.direction());
    }

    @Test
    void rejectsOutOfRangeAndUnlistedSortFields() {
        assertThrows(ApiValidationException.class, () -> PagingParameters.of(-1, 20, null, Set.of()));
        assertThrows(ApiValidationException.class, () -> PagingParameters.of(0, 101, null, Set.of()));
        assertThrows(ApiValidationException.class, () -> PagingParameters.of(0, 20, "password,asc", Set.of("name")));
    }
}
