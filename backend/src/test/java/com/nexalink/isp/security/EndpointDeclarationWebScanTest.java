package com.nexalink.isp.security;

import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.SpringApplication;
import com.nexalink.isp.IspApplication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.*;

class EndpointDeclarationWebScanTest {
    @Test
    void webModeStartupScanRejectsAnUndeclaredEndpoint() {
        SpringApplication application = new SpringApplication(IspApplication.class);
        application.setWebApplicationType(WebApplicationType.SERVLET);
        application.setAdditionalProfiles("test");
        application.addInitializers(context -> context.getBeanFactory().registerSingleton(
                "undeclaredTestController", new UndeclaredController()));
        RuntimeException failure = assertThrows(RuntimeException.class,
                () -> application.run("--server.port=0", "--spring.main.banner-mode=off"));
        assertTrue(hasMessage(failure, "Endpoint must declare"), failure.toString());
    }

    private static boolean hasMessage(Throwable failure, String expected) {
        for (Throwable current = failure; current != null; current = current.getCause()) {
            if (current.getMessage() != null && current.getMessage().contains(expected)) return true;
        }
        return false;
    }

    @RestController
    static class UndeclaredController {
        @GetMapping("/test/undeclared")
        String endpoint() { return "test"; }
    }
}
