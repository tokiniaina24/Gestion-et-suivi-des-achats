package mg.udx.projet_gest.identity.user;

import jakarta.validation.Valid;
import mg.udx.projet_gest.common.web.PageResponse;
import mg.udx.projet_gest.identity.user.dto.UserRequests.CreateUser;
import mg.udx.projet_gest.identity.user.dto.UserRequests.UpdateRoles;
import mg.udx.projet_gest.identity.user.dto.UserRequests.UpdateStatus;
import mg.udx.projet_gest.identity.user.dto.UserRequests.UpdateUser;
import mg.udx.projet_gest.identity.user.dto.UserSummary;
import mg.udx.projet_gest.security.SecurityUtils;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/** Gestion des comptes — réservée à l'administrateur (doc 05 §5.4). */
@RestController
@RequestMapping("/api/v1/users")
@PreAuthorize("hasRole('ADMINISTRATEUR')")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    public PageResponse<UserSummary> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String agencyId,
            @RequestParam(required = false) String serviceId,
            @RequestParam(required = false) Boolean active,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) String sort) {
        return userService.list(UserFilter.of(q, role, agencyId, serviceId, active), page, size, sort);
    }

    @GetMapping("/{id}")
    public UserSummary get(@PathVariable UUID id) {
        return userService.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserService.CreatedUser create(@Valid @RequestBody CreateUser request) {
        return userService.create(request);
    }

    @PutMapping("/{id}")
    public UserSummary update(@PathVariable UUID id, @Valid @RequestBody UpdateUser request) {
        return userService.update(id, request);
    }

    @PutMapping("/{id}/roles")
    public UserSummary updateRoles(@PathVariable UUID id, @RequestBody UpdateRoles request) {
        return userService.updateRoles(id, request.roleCodes(), SecurityUtils.currentUserId());
    }

    @PatchMapping("/{id}/status")
    public UserSummary updateStatus(@PathVariable UUID id, @RequestBody UpdateStatus request) {
        return userService.setStatus(id, request.active(), SecurityUtils.currentUserId());
    }

    @PostMapping("/{id}/password-reset")
    public ResponseEntity<Map<String, String>> resetPassword(@PathVariable UUID id) {
        return ResponseEntity.ok(Map.of("temporaryPassword", userService.resetPassword(id)));
    }
}
