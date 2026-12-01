package com.nexalink.isp.common.api;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ApiExceptionHandlerTest {
    private final MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new ProbeController())
            .setControllerAdvice(new ApiExceptionHandler(Clock.fixed(
                    Instant.parse("2026-11-28T12:00:00Z"), ZoneOffset.UTC)))
            .addFilters(new RequestSecurityFilter())
            .build();

    @Test
    void validationErrorUsesStandardBodyAndSecurityHeaders() throws Exception {
        mockMvc.perform(post("/api/v1/probe").header("X-Correlation-Id", "client-supplied")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\" \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().exists("X-Correlation-Id"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "no-referrer"))
                .andExpect(header().string("Content-Security-Policy", "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' data: blob:; font-src 'self' data:; object-src 'none'; base-uri 'self'; frame-ancestors 'none'; form-action 'self'"))
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_FAILED"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors[0].field").value("name"))
                .andExpect(jsonPath("$.correlationId").value(org.hamcrest.Matchers.not("client-supplied")))
                .andExpect(jsonPath("$.timestamp").value("2026-11-28T12:00:00Z"));
    }

    @Test
    void malformedJsonUsesStandardErrorBody() throws Exception {
        mockMvc.perform(post("/api/v1/probe").contentType(MediaType.APPLICATION_JSON).content("{"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MALFORMED_REQUEST"))
                .andExpect(jsonPath("$.detail").value("The request body is invalid."));
    }

    @RestController
    static class ProbeController {
        @PostMapping("/api/v1/probe")
        String probe(@RequestBody ProbeRequest request) {
            if (request.name().isBlank()) {
                throw new ApiValidationException(List.of(new ApiErrorResponse.FieldError(
                        "name", "REQUIRED", "Name is required.")));
            }
            return request.name();
        }
    }

    record ProbeRequest(String name) {
    }
}
