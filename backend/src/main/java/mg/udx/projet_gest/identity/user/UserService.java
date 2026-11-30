package mg.udx.projet_gest.identity.user;

import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.common.web.PageResponse;
import mg.udx.projet_gest.identity.auth.RefreshTokenRepository;
import mg.udx.projet_gest.identity.organization.AgencyEntity;
import mg.udx.projet_gest.identity.organization.AgencyRepository;
import mg.udx.projet_gest.identity.organization.OrgServiceRepository;
import mg.udx.projet_gest.identity.organization.ServiceEntity;
import mg.udx.projet_gest.identity.role.RoleEntity;
import mg.udx.projet_gest.identity.role.RoleRepository;
import mg.udx.projet_gest.identity.user.dto.UserRequests.CreateUser;
import mg.udx.projet_gest.identity.user.dto.UserRequests.UpdateUser;
import mg.udx.projet_gest.identity.user.dto.UserSummary;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Service
public class UserService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<String> SORTABLE = Set.of(
            "firstName", "lastName", "email", "employeeNumber", "createdAt", "lastLoginAt", "active");

    private final UserRepository users;
    private final RoleRepository roles;
    private final AgencyRepository agencies;
    private final OrgServiceRepository services;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository users,
                       RoleRepository roles,
                       AgencyRepository agencies,
                       OrgServiceRepository services,
                       RefreshTokenRepository refreshTokens,
                       PasswordEncoder passwordEncoder) {
        this.users = users;
        this.roles = roles;
        this.agencies = agencies;
        this.services = services;
        this.refreshTokens = refreshTokens;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserSummary> list(UserFilter filter, int page, int size, String sort) {
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100), parseSort(sort));
        return PageResponse.of(users.findAll(filter.toSpecification(), pageable), UserSummary::from);
    }

    @Transactional(readOnly = true)
    public UserSummary get(UUID id) {
        return UserSummary.from(require(id));
    }

    @Transactional
    public CreatedUser create(CreateUser request) {
        String email = request.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCaseAndDeletedAtIsNull(email)) {
            throw new ApiException(ErrorCode.CONFLICT, "Cette adresse email est déjà utilisée.",
                    Map.of("email", "Adresse déjà utilisée"));
        }
        if (users.existsByEmployeeNumber(request.employeeNumber())) {
            throw new ApiException(ErrorCode.CONFLICT, "Ce matricule est déjà utilisé.",
                    Map.of("employeeNumber", "Matricule déjà utilisé"));
        }

        UserEntity user = new UserEntity();
        user.setEmployeeNumber(request.employeeNumber().trim());
        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);
        user.setPhone(request.phone());
        user.setAgency(request.agencyId() != null ? agency(request.agencyId()) : null);
        user.setService(request.serviceId() != null ? service(request.serviceId()) : null);
        user.setActive(true);
        user.setMustChangePassword(true);
        user.setCreatedAt(Instant.now());

        List<String> requestedRoles = request.roles() == null || request.roles().isEmpty()
                ? List.of("DEMANDEUR")
                : request.roles();
        user.setRoles(new HashSet<>(resolveRoles(requestedRoles)));

        String temporaryPassword = temporaryPassword();
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        users.save(user);

        return new CreatedUser(UserSummary.from(user), temporaryPassword);
    }

    @Transactional
    public UserSummary update(UUID id, UpdateUser request) {
        UserEntity user = require(id);
        String email = request.email().trim().toLowerCase();
        users.findByEmailIgnoreCaseAndDeletedAtIsNull(email).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new ApiException(ErrorCode.CONFLICT, "Cette adresse email est déjà utilisée.",
                        Map.of("email", "Adresse déjà utilisée"));
            }
        });

        user.setFirstName(request.firstName().trim());
        user.setLastName(request.lastName().trim());
        user.setEmail(email);
        user.setPhone(request.phone());
        user.setAgency(request.agencyId() != null ? agency(request.agencyId()) : null);
        user.setService(request.serviceId() != null ? service(request.serviceId()) : null);
        user.setUpdatedAt(Instant.now());
        return UserSummary.from(user);
    }

    @Transactional
    public UserSummary updateRoles(UUID id, List<String> roleCodes, UUID actorId) {
        UserEntity user = require(id);
        if (roleCodes == null || roleCodes.isEmpty()) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "Un utilisateur doit conserver au moins un rôle.", Map.of("roleCodes", "Au moins un rôle"));
        }

        boolean losesAdmin = user.hasRole("ADMINISTRATEUR") && !roleCodes.contains("ADMINISTRATEUR");
        if (losesAdmin && user.isActive() && users.countActiveAdmins() <= 1) {
            throw new ApiException(ErrorCode.LAST_ADMIN,
                    "Impossible de retirer le dernier administrateur actif.");
        }
        if (id.equals(actorId) && losesAdmin) {
            throw new ApiException(ErrorCode.LAST_ADMIN, "Vous ne pouvez pas retirer votre propre rôle administrateur.");
        }

        user.setRoles(new HashSet<>(resolveRoles(roleCodes)));
        user.setUpdatedAt(Instant.now());
        return UserSummary.from(user);
    }

    @Transactional
    public UserSummary setStatus(UUID id, boolean active, UUID actorId) {
        UserEntity user = require(id);
        if (id.equals(actorId) && !active) {
            throw new ApiException(ErrorCode.CONFLICT, "Vous ne pouvez pas désactiver votre propre compte.");
        }
        if (!active && user.hasRole("ADMINISTRATEUR") && users.countActiveAdmins() <= 1) {
            throw new ApiException(ErrorCode.LAST_ADMIN,
                    "Impossible de désactiver le dernier administrateur actif.");
        }

        user.setActive(active);
        user.setUpdatedAt(Instant.now());
        if (!active) {
            refreshTokens.revokeAllForUser(user.getId(), Instant.now());
        }
        return UserSummary.from(user);
    }

    @Transactional
    public String resetPassword(UUID id) {
        UserEntity user = require(id);
        String temporaryPassword = temporaryPassword();
        user.setPasswordHash(passwordEncoder.encode(temporaryPassword));
        user.setMustChangePassword(true);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        user.setUpdatedAt(Instant.now());
        refreshTokens.revokeAllForUser(user.getId(), Instant.now());
        return temporaryPassword;
    }

    @Transactional(readOnly = true)
    public UserEntity require(UUID id) {
        return users.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Utilisateur introuvable."));
    }

    private List<RoleEntity> resolveRoles(List<String> codes) {
        List<RoleEntity> found = roles.findByCodeIn(codes);
        if (found.size() != codes.size()) {
            Set<String> unknown = new HashSet<>(codes);
            found.forEach(role -> unknown.remove(role.getCode()));
            throw new ApiException(ErrorCode.VALIDATION_ERROR,
                    "Rôle inconnu : " + String.join(", ", unknown), Map.of("roleCodes", "Rôle inconnu"));
        }
        return found;
    }

    private AgencyEntity agency(UUID id) {
        return agencies.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Agence introuvable."));
    }

    private ServiceEntity service(UUID id) {
        return services.findById(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Service introuvable."));
    }

    private static Sort parseSort(String sort) {
        if (sort == null || sort.isBlank()) {
            return Sort.by(Sort.Direction.ASC, "lastName");
        }
        String[] parts = sort.split(",");
        String property = parts[0].trim();
        if (!SORTABLE.contains(property)) {
            return Sort.by(Sort.Direction.ASC, "lastName");
        }
        Sort.Direction direction = parts.length > 1 && parts[1].equalsIgnoreCase("desc")
                ? Sort.Direction.DESC
                : Sort.Direction.ASC;
        return Sort.by(direction, property);
    }

    /** Mot de passe temporaire respectant la politique (10 car., maj., min., chiffre). */
    public static String temporaryPassword() {
        byte[] bytes = new byte[8];
        RANDOM.nextBytes(bytes);
        String core = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
                .replace('-', 'x')
                .replace('_', 'y');
        return "Tmp" + core + "aA1";
    }

    public record CreatedUser(UserSummary user, String temporaryPassword) {
    }

    public static Optional<String> blank(String value) {
        return value == null || value.isBlank() ? Optional.empty() : Optional.of(value);
    }
}
