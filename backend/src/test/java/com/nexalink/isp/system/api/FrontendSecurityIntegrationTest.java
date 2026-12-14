package com.nexalink.isp.system.api;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class FrontendSecurityIntegrationTest {
    private static final String CSP = "default-src 'self'; script-src 'self'; style-src 'self' 'unsafe-inline'; "
            + "img-src 'self' data: blob:; font-src 'self' data:; object-src 'none'; base-uri 'self'; "
            + "frame-ancestors 'none'; form-action 'self'";

    @Value("${local.server.port}")
    private int port;

    @Test
    void rootResponseHasExpectedCspAndLocalIndexWithoutInlineExecution() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/")).GET().build();
        HttpResponse<String> response = HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode());
        assertEquals(CSP, response.headers().firstValue("Content-Security-Policy").orElse(null));
        assertEquals("camera=(self), microphone=(), geolocation=()",
                response.headers().firstValue("Permissions-Policy").orElse(null));
        assertEquals("same-origin", response.headers().firstValue("Cross-Origin-Resource-Policy").orElse(null));
        assertEquals("no-cache, no-store, must-revalidate", response.headers().firstValue("Cache-Control").orElse(null));
        String index = response.body();
        assertNotNull(index);
        assertTrue(index.contains("<link") && index.contains("rel=\"stylesheet\""), "styles must use a linked stylesheet");
        assertFalse(index.matches("(?is).*<script\\b(?![^>]*\\bsrc=)[^>]*>.*"), "index must not contain inline scripts");
        assertFalse(index.matches("(?is).*\\son[a-z]+\\s*=.*"), "index must not contain inline event handlers");
        assertFalse(index.matches("(?is).*https?://.*"), "index must not reference external HTTP resources");
        assertFalse(CSP.matches("(?is).*script-src[^;]*'unsafe-(inline|eval)'.*"), "script-src must remain strict");
    }

    @Test
    void sessionFilterRecognizesCanonicalPathVariantsOverHttp() throws Exception {
        for (String path : new String[]{
                "//api/v1/auth/session",
                "/api//v1/auth/session",
                "/api/v1/./auth/session",
                "/api/v1/auth/session;x=1",
                "/api/v1/auth/session/",
                "/api/v1/auth/%2e/session"
        }) {
            String response = rawHttp("GET", path);
            assertTrue(response.startsWith("HTTP/1.1 401"), path + " should be session protected: " + response);
            assertTrue(response.contains("AUTH_SESSION_EXPIRED"), path + " should reach session authentication");
            assertStandardFilterError(response);
        }
    }

    @Test
    void csrfFilterRecognizesCanonicalApiPathOverHttp() throws Exception {
        String response = rawHttp("POST", "/api//v1/auth/logout");
        assertTrue(response.startsWith("HTTP/1.1 403"), response);
        assertTrue(response.contains("CSRF_INVALID"), response);
        assertStandardFilterError(response);
    }

    private void assertStandardFilterError(String response) {
        assertTrue(response.contains("X-Correlation-Id:"), response);
        assertTrue(response.contains("Cache-Control: no-store"), response);
        assertTrue(response.contains("X-Content-Type-Options: nosniff"), response);
        assertTrue(response.contains("X-Frame-Options: DENY"), response);
        assertTrue(response.contains("Referrer-Policy: no-referrer"), response);
        assertTrue(response.contains("Permissions-Policy: camera=(self), microphone=(), geolocation=()"), response);
        assertTrue(response.contains("Cross-Origin-Resource-Policy: same-origin"), response);
        assertTrue(response.contains("Content-Security-Policy: " + CSP), response);
        assertTrue(response.contains("\"type\":\"https://isp.local/errors/"), response);
        assertTrue(response.contains("\"fieldErrors\":[]"), response);
        assertTrue(response.contains("\"timestamp\":"), response);
    }

    private String rawHttp(String method, String path) throws Exception {
        try (Socket socket = new Socket("127.0.0.1", port)) {
            socket.getOutputStream().write((method + " " + path + " HTTP/1.1\r\n"
                    + "Host: localhost\r\nConnection: close\r\nContent-Length: 0\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
