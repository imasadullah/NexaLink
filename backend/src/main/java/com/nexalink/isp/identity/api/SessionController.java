package com.nexalink.isp.identity.api;

import com.nexalink.isp.identity.application.AuthService;
import com.nexalink.isp.identity.application.SessionAdministrationService;
import com.nexalink.isp.security.RequiresPermission;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/v1/sessions")
public class SessionController {
    private final SessionAdministrationService sessions;

    public SessionController(SessionAdministrationService sessions) {
        this.sessions = sessions;
    }

    @GetMapping
    @RequiresPermission("session.manage")
    public SessionAdministrationService.Page list(@RequestParam(defaultValue = "0") int page,
                                                   @RequestParam(defaultValue = "20") int size) {
        return sessions.list(page, size);
    }

    @PostMapping("/{publicId}/end")
    @RequiresPermission("session.manage")
    public ResponseEntity<Void> end(@PathVariable String publicId, HttpServletRequest request) {
        AuthService.Profile profile = (AuthService.Profile) request.getAttribute(SessionAuthenticationFilter.CURRENT_PROFILE);
        sessions.end(profile.id(), publicId);
        return ResponseEntity.noContent().build();
    }
}
