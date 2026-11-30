package com.nexalink.isp.security;

import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;

@Component
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
public class EndpointDeclarationValidator implements ApplicationListener<ContextRefreshedEvent> {
    private final RequestMappingHandlerMapping mappings;

    public EndpointDeclarationValidator(RequestMappingHandlerMapping mappings) { this.mappings = mappings; }

    @Override public void onApplicationEvent(ContextRefreshedEvent event) {
        for (var mapping : mappings.getHandlerMethods().entrySet()) {
            HandlerMethod method = mapping.getValue();
            // Spring Boot's framework error renderer is outside the application API contract.
            if (method.getBeanType().getName().equals("org.springframework.boot.webmvc.autoconfigure.error.BasicErrorController")) continue;
            validateDeclaration(method, mapping.getKey().getPatternValues());
        }
    }

    static void validateDeclaration(HandlerMethod method, java.util.Set<String> paths) {
        RequiresPermission permission = method.getMethodAnnotation(RequiresPermission.class);
        boolean authenticatedOnly = method.hasMethodAnnotation(AuthenticatedOnly.class);
        if (permission != null && permission.value().length == 0)
            throw new IllegalStateException("@RequiresPermission must declare at least one permission: " + method);
        if (authenticatedOnly && (!method.getBeanType().getName().equals("com.nexalink.isp.identity.api.AuthController")
                || paths.isEmpty() || paths.stream().anyMatch(path -> !path.startsWith("/api/v1/auth/"))))
            throw new IllegalStateException("@AuthenticatedOnly is restricted to auth lifecycle endpoints: " + method);
        if (!method.hasMethodAnnotation(PublicEndpoint.class) && permission == null && !authenticatedOnly)
            throw new IllegalStateException("Endpoint must declare nonempty @RequiresPermission, @AuthenticatedOnly, or @PublicEndpoint: " + method);
    }
}
