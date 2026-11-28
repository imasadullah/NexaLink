package com.nexalink.isp.common.api;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LoopbackHostInterceptorTest {
    @Test
    void acceptsLoopbackAuthoritiesWithOptionalValidPort() {
        assertTrue(LoopbackHostInterceptor.isLoopbackAuthority("localhost:8080"));
        assertTrue(LoopbackHostInterceptor.isLoopbackAuthority("127.0.0.1"));
        assertTrue(LoopbackHostInterceptor.isLoopbackAuthority("[::1]:65535"));
    }

    @Test
    void rejectsRemoteMalformedAndInvalidPortAuthorities() {
        assertFalse(LoopbackHostInterceptor.isLoopbackAuthority("example.com"));
        assertFalse(LoopbackHostInterceptor.isLoopbackAuthority("localhost.evil"));
        assertFalse(LoopbackHostInterceptor.isLoopbackAuthority("localhost:65536"));
        assertFalse(LoopbackHostInterceptor.isLoopbackAuthority(null));
    }
}
