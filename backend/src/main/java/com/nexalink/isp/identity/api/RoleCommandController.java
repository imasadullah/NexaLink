package com.nexalink.isp.identity.api;

import com.nexalink.isp.identity.application.AuthService;
import com.nexalink.isp.identity.application.RoleAdministrationService;
import com.nexalink.isp.identity.api.SessionAuthenticationFilter;
import com.nexalink.isp.security.RequiresPermission;
import com.nexalink.isp.security.RequiresRecentAuth;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/v1/roles")
public class RoleCommandController {
    private final RoleAdministrationService administration;
    private final RoleQueryController queries;

    public RoleCommandController(RoleAdministrationService administration, RoleQueryController queries) {
        this.administration = administration;
        this.queries = queries;
    }

    @PostMapping
    @RequiresPermission("role.manage")
    @RequiresRecentAuth
    public ResponseEntity<RoleQueryController.RoleDetail> create(@RequestBody CreateRoleRequest body,
                                                                   HttpServletRequest request) {
        var result = administration.create(actor(request), body.name(), body.description());
        return ResponseEntity.status(HttpStatus.CREATED).body(queries.get(result.publicId()));
    }

    @PutMapping("/{publicId}")
    @RequiresPermission("role.manage")
    @RequiresRecentAuth
    public RoleQueryController.RoleDetail update(@PathVariable String publicId,
                                                  @RequestBody UpdateRoleRequest body,
                                                  HttpServletRequest request) {
        administration.update(actor(request), publicId, body.name(), body.description(), body.active(), body.version());
        return queries.get(publicId);
    }

    @DeleteMapping("/{publicId}")
    @RequiresPermission("role.manage")
    public ResponseEntity<Void> delete(@PathVariable String publicId, HttpServletRequest request) {
        administration.delete(actor(request), publicId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{publicId}/permissions")
    @RequiresPermission("role.manage")
    @RequiresRecentAuth
    public RoleQueryController.RoleDetail setPermissions(@PathVariable String publicId,
            @RequestBody SetPermissionsRequest body, HttpServletRequest request) {
        AuthService.Profile profile = (AuthService.Profile) request.getAttribute(SessionAuthenticationFilter.CURRENT_PROFILE);
        administration.setPermissions(profile.id(), profile, publicId,
                body.permissions() == null ? null : body.permissions().stream()
                        .map(item -> item == null ? null : new RoleAdministrationService.PermissionAssignment(item.permissionCode(), item.dataScope()))
                        .toList(), body.version());
        return queries.get(publicId);
    }

    @PostMapping("/{publicId}/reset-to-default")
    @RequiresPermission("role.manage")
    @RequiresRecentAuth
    public RoleQueryController.RoleDetail resetToDefault(@PathVariable String publicId, HttpServletRequest request) {
        AuthService.Profile profile = (AuthService.Profile) request.getAttribute(SessionAuthenticationFilter.CURRENT_PROFILE);
        administration.resetToDefault(profile.id(), profile, publicId);
        return queries.get(publicId);
    }

    private static String actor(HttpServletRequest request) {
        AuthService.Profile profile = (AuthService.Profile) request.getAttribute(SessionAuthenticationFilter.CURRENT_PROFILE);
        return profile.id();
    }

    public record CreateRoleRequest(String name, String description) {}
    public record UpdateRoleRequest(String name, String description, Boolean active, Integer version) {}
    public record SetPermissionsRequest(List<PermissionRequest> permissions, Integer version) {}
    public record PermissionRequest(String permissionCode, String dataScope) {}
}
