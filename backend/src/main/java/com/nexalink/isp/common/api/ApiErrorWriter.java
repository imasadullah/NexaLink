package com.nexalink.isp.common.api;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class ApiErrorWriter {
    private final Clock clock;
    private final ObjectMapper objectMapper;

    public ApiErrorWriter(Clock clock, ObjectMapper objectMapper) {
        this.clock = clock;
        this.objectMapper = objectMapper;
    }

    public void write(HttpServletRequest request, HttpServletResponse response, int status,
                      String code, String title, String detail) throws IOException {
        Object value = request.getAttribute(RequestSecurityFilter.CORRELATION_ID_ATTRIBUTE);
        String correlationId = value instanceof String id ? id : UUID.randomUUID().toString();
        response.setHeader(RequestSecurityFilter.CORRELATION_ID_HEADER, correlationId);
        response.setHeader("Cache-Control", "no-store");
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        ApiErrorResponse body = new ApiErrorResponse("https://isp.local/errors/" + code, title, status,
                code, detail, List.of(), correlationId, Instant.now(clock));
        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
