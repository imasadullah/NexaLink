package com.nexalink.isp.security;

import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@Component
public class EndpointDeclarationValidator implements ApplicationListener<ContextRefreshedEvent> {
    private final RequestMappingHandlerMapping mappings;

    public EndpointDeclarationValidator(RequestMappingHandlerMapping mappings) { this.mappings = mappings; }

    @Override public void onApplicationEvent(ContextRefreshedEvent event) {
        for (var mapping : mappings.getHandlerMethods().entrySet()) {
            HandlerMethod method = mapping.getValue();
            // Spring Boot's framework error renderer is outside the application API contract.
            if (method.getBeanType().getName().equals("org.springframework.boot.webmvc.autoconfigure.error.BasicErrorController")) continue;
            validateDeclaration(method);
        }
    }

    static void validateDeclaration(HandlerMethod method) {
        if (!method.hasMethodAnnotation(PublicEndpoint.class) && !method.hasMethodAnnotation(RequiresPermission.class))
            throw new IllegalStateException("Endpoint must declare @RequiresPermission or @PublicEndpoint: " + method);
    }
}
