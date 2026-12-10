package com.nexalink.isp.identity;

import com.nexalink.isp.identity.api.CsrfFilter;
import com.nexalink.isp.identity.api.CsrfController;
import com.nexalink.isp.common.api.ApiErrorWriter;
import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

class CsrfFilterTest {
    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private final CsrfFilter filter = new CsrfFilter(new ApiErrorWriter(clock, JsonMapper.builder().build()));

    @Test
    void rejectsStateChangingApiRequestWithoutDoubleSubmitToken() throws Exception {
        MockHttpServletRequest request = request();
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(403);
        assertThat(response.getContentAsString()).contains("CSRF_INVALID");
        assertThat(response.getHeader("X-Correlation-Id")).isNotBlank();
        assertThat(response.getHeader("Cache-Control")).isEqualTo("no-store");
        assertThat(((MockFilterChain) chain).getRequest()).isNull();
    }

    @Test
    void permitsMatchingCookieAndHeaderToken() throws Exception {
        MockHttpServletRequest request = request();
        request.setCookies(new jakarta.servlet.http.Cookie(CsrfController.COOKIE_NAME, "valid-token"));
        request.addHeader("X-CSRF-Token", "valid-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isSameAs(request);
    }

    private MockHttpServletRequest request() {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRequestURI("/api/v1/auth/login");
        return request;
    }
}
