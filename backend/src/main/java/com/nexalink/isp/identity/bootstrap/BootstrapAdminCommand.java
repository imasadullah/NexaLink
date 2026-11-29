package com.nexalink.isp.identity.bootstrap;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import java.io.Console;

@Component
public class BootstrapAdminCommand implements ApplicationRunner {
    private final BootstrapAdminService bootstrap;

    public BootstrapAdminCommand(BootstrapAdminService bootstrap) {
        this.bootstrap = bootstrap;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!args.getNonOptionArgs().contains("bootstrap-admin")) return;
        if (bootstrap.isInitialized()) {
            throw new IllegalStateException("NexaLink is already initialized; bootstrap-admin made no changes.");
        }
        Console console = System.console();
        if (console == null) {
            throw new IllegalStateException("bootstrap-admin requires an interactive console.");
        }
        String business = console.readLine("Business name: ");
        String username = console.readLine("Owner username: ");
        String fullName = console.readLine("Owner full name: ");
        BootstrapAdminService.BootstrapCredentials credentials = bootstrap.initialize(
                business, username, fullName, System.getProperty("user.name"));
        console.printf("%nProvisioning complete. Store these one-time credentials safely.%nUsername: %s%nInitial password: %s%nRecovery code: %s%n",
                credentials.username(), credentials.initialPassword(), credentials.recoveryCode());
    }
}
