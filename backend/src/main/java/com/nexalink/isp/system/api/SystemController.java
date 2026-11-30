package com.nexalink.isp.system.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import com.nexalink.isp.security.PublicEndpoint;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/v1/system")
public class SystemController {
    @GetMapping("/ping")
    @PublicEndpoint
    public PingResponse ping() {
        return new PingResponse("OK");
    }
}
