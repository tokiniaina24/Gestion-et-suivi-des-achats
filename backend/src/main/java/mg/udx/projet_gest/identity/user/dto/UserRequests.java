package mg.udx.projet_gest.identity.user.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.UUID;

public final class UserRequests {

    private UserRequests() {
    }

    public record CreateUser(
            @NotBlank @Size(max = 30) String employeeNumber,
            @NotBlank @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            @NotBlank @Email @Size(max = 160) String email,
            @Size(max = 30) String phone,
            UUID agencyId,
            UUID serviceId,
            List<String> roles
    ) {
    }

    public record UpdateUser(
            @NotBlank @Size(max = 80) String firstName,
            @NotBlank @Size(max = 80) String lastName,
            @NotBlank @Email @Size(max = 160) String email,
            @Size(max = 30) String phone,
            UUID agencyId,
            UUID serviceId
    ) {
    }

    public record UpdateRoles(List<String> roleCodes) {
    }

    public record UpdateStatus(boolean active) {
    }
}
