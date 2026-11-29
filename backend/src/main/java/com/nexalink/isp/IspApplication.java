package com.nexalink.isp;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.WebApplicationType;

@SpringBootApplication
public class IspApplication {
    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(IspApplication.class);
        if (args.length > 0 && "bootstrap-admin".equals(args[0])) {
            application.setWebApplicationType(WebApplicationType.NONE);
        }
        application.run(args);
    }
}
