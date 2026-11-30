package mg.udx.projet_gest.identity.user.dto;

import mg.udx.projet_gest.identity.organization.AgencyEntity;
import mg.udx.projet_gest.identity.organization.ServiceEntity;
import mg.udx.projet_gest.identity.user.UserEntity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Projection d'un utilisateur pour les listes et les en-têtes de session. */
public record UserSummary(
        UUID id,
        String employeeNumber,
        String firstName,
        String lastName,
        String email,
        String phone,
        boolean active,
        boolean mustChangePassword,
        Instant lastLoginAt,
        List<String> roles,
        OrganizationRef agency,
        OrganizationRef service
) {

    public record OrganizationRef(UUID id, String code, String name) {
        public static OrganizationRef of(AgencyEntity agency) {
            return agency == null ? null : new OrganizationRef(agency.getId(), agency.getCode(), agency.getName());
        }

        public static OrganizationRef of(ServiceEntity service) {
            return service == null ? null : new OrganizationRef(service.getId(), service.getCode(), service.getName());
        }
    }

    public static UserSummary from(UserEntity user) {
        return new UserSummary(
                user.getId(),
                user.getEmployeeNumber(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getPhone(),
                user.isActive(),
                user.isMustChangePassword(),
                user.getLastLoginAt(),
                user.getRoles().stream().map(role -> role.getCode()).sorted().toList(),
                OrganizationRef.of(user.getAgency()),
                OrganizationRef.of(user.getService()));
    }
}
