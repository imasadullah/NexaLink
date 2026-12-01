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
        String index = response.body();
        assertNotNull(index);
        assertTrue(index.contains("<link") && index.contains("rel=\"stylesheet\""), "styles must use a linked stylesheet");
        assertFalse(index.matches("(?is).*<script\\b(?![^>]*\\bsrc=)[^>]*>.*"), "index must not contain inline scripts");
        assertFalse(index.matches("(?is).*\\son[a-z]+\\s*=.*"), "index must not contain inline event handlers");
        assertFalse(index.matches("(?is).*https?://.*"), "index must not reference external HTTP resources");
        assertFalse(CSP.matches("(?is).*script-src[^;]*'unsafe-(inline|eval)'.*"), "script-src must remain strict");
    }
}
