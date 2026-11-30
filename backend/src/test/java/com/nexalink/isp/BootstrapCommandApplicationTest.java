package com.nexalink.isp;

import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.web.server.WebServer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import com.nexalink.isp.common.api.RequestSecurityFilter;
import com.nexalink.isp.identity.api.AuthController;
import com.nexalink.isp.identity.api.CsrfFilter;
import com.nexalink.isp.identity.api.SessionAuthenticationFilter;
import com.nexalink.isp.security.AuthorizationConfiguration;
import com.nexalink.isp.security.EndpointDeclarationValidator;

import static org.junit.jupiter.api.Assertions.*;

class BootstrapCommandApplicationTest {
    @Test
    void commandModeApplicationStartsWithoutWebOrScheduledServices() {
        // Configure the same NONE mode chosen for bootstrap-admin, but do not pass the
        // command argument to ApplicationRunner: provisioning remains out of this test.
        var application = IspApplication.createApplication("bootstrap-admin");
        assertEquals(WebApplicationType.NONE, application.getWebApplicationType());
        try (ConfigurableApplicationContext context = application.run("--spring.profiles.active=test")) {
            assertTrue(context.getBeansOfType(WebServer.class).isEmpty());
            assertTrue(context.getBeansOfType(RequestMappingHandlerMapping.class).isEmpty());
            assertTrue(context.getBeansOfType(EndpointDeclarationValidator.class).isEmpty());
            assertTrue(context.getBeansOfType(AuthorizationConfiguration.class).isEmpty());
            assertTrue(context.getBeansOfType(RequestSecurityFilter.class).isEmpty());
            assertTrue(context.getBeansOfType(CsrfFilter.class).isEmpty());
            assertTrue(context.getBeansOfType(SessionAuthenticationFilter.class).isEmpty());
            assertTrue(context.getBeansOfType(AuthController.class).isEmpty());
            assertTrue(context.getBeansOfType(TaskScheduler.class).isEmpty());
            assertTrue(context.getBeansOfType(ScheduledAnnotationBeanPostProcessor.class).isEmpty());
        }
    }
}
