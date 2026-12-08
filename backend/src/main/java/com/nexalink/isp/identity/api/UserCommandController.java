package com.nexalink.isp.identity.api;

import com.nexalink.isp.identity.application.AuthService;
import com.nexalink.isp.identity.application.UserAdministrationService;
import com.nexalink.isp.security.RequiresPermission;
import com.nexalink.isp.security.RequiresRecentAuth;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@ConditionalOnWebApplication(type=ConditionalOnWebApplication.Type.SERVLET)
@RequestMapping("/api/v1/users")
public class UserCommandController {
    private final UserAdministrationService administration;
    private final UserQueryController queries;
    public UserCommandController(UserAdministrationService administration,UserQueryController queries) { this.administration=administration;this.queries=queries; }

    @PostMapping @RequiresPermission("user.manage") @RequiresRecentAuth
    public ResponseEntity<CreateUserResponse> create(@RequestBody CreateUserRequest body,HttpServletRequest request) {
        var created=administration.create(actor(request),body.username(),body.fullName(),body.phone(),body.email());
        return ResponseEntity.status(HttpStatus.CREATED).body(new CreateUserResponse(queries.get(created.publicId()),created.temporaryPassword()));
    }
    @PutMapping("/{publicId}") @RequiresPermission("user.manage")
    public UserQueryController.UserSummary update(@PathVariable String publicId,@RequestBody UpdateUserRequest body,HttpServletRequest request) {
        administration.update(actor(request),publicId,body.username(),body.fullName(),body.phone(),body.email(),body.version());
        return queries.get(publicId);
    }
    @PostMapping("/{publicId}/activate") @RequiresPermission("user.manage") @RequiresRecentAuth
    public UserQueryController.UserSummary activate(@PathVariable String publicId,HttpServletRequest request) {
        administration.setActive(actor(request),publicId,true);return queries.get(publicId);
    }
    @PostMapping("/{publicId}/deactivate") @RequiresPermission("user.manage") @RequiresRecentAuth
    public UserQueryController.UserSummary deactivate(@PathVariable String publicId,HttpServletRequest request) {
        administration.setActive(actor(request),publicId,false);return queries.get(publicId);
    }
    @PostMapping("/{publicId}/unlock") @RequiresPermission("user.manage") @RequiresRecentAuth
    public UserQueryController.UserSummary unlock(@PathVariable String publicId,HttpServletRequest request) {
        administration.unlock(actor(request),publicId);return queries.get(publicId);
    }
    @PostMapping("/{publicId}/reset-password") @RequiresPermission("user.manage") @RequiresRecentAuth
    public ResetPasswordResponse resetPassword(@PathVariable String publicId,HttpServletRequest request) {
        var reset=administration.resetPassword(actor(request),publicId);
        return new ResetPasswordResponse(queries.get(publicId),reset.temporaryPassword());
    }
    @PutMapping("/{publicId}/roles") @RequiresPermission("user.manage") @RequiresRecentAuth
    public UserQueryController.UserSummary assignRoles(@PathVariable String publicId,@RequestBody RoleAssignmentRequest body,HttpServletRequest request) {
        AuthService.Profile profile=(AuthService.Profile)request.getAttribute(SessionAuthenticationFilter.CURRENT_PROFILE);
        administration.assignRoles(profile.id(),profile,publicId,body.roleIds());
        return queries.get(publicId);
    }
    private static String actor(HttpServletRequest request) {
        AuthService.Profile profile=(AuthService.Profile)request.getAttribute(SessionAuthenticationFilter.CURRENT_PROFILE);return profile.id();
    }
    public record ResetPasswordResponse(UserQueryController.UserSummary user,String temporaryPassword) {}
    public record CreateUserRequest(String username,String fullName,String phone,String email) {}
    public record UpdateUserRequest(String username,String fullName,String phone,String email,Integer version) {}
    public record RoleAssignmentRequest(List<String> roleIds) {}
    public record CreateUserResponse(UserQueryController.UserSummary user,String temporaryPassword) {}
}
