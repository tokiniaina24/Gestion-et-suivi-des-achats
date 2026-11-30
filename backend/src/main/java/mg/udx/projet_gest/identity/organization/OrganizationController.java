package mg.udx.projet_gest.identity.organization;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Agences et services : lecture pour tous, écriture réservée à l'administrateur. */
@RestController
@RequestMapping("/api/v1")
public class OrganizationController {

    private final AgencyRepository agencies;
    private final OrgServiceRepository services;

    public OrganizationController(AgencyRepository agencies, OrgServiceRepository services) {
        this.agencies = agencies;
        this.services = services;
    }

    // ------------------------------------------------------------------ agences

    @GetMapping("/agencies")
    @Transactional(readOnly = true)
    public List<AgencyDto> listAgencies(@RequestParam(defaultValue = "false") boolean includeInactive) {
        return agencies.findAll().stream()
                .filter(agency -> agency.getDeletedAt() == null)
                .filter(agency -> includeInactive || agency.isActive())
                .sorted(Comparator.comparing(AgencyEntity::getName))
                .map(AgencyDto::from)
                .toList();
    }

    @PostMapping("/agencies")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public AgencyDto createAgency(@Valid @RequestBody AgencyRequest request) {
        if (agencies.findAll().stream().anyMatch(a -> a.getCode().equalsIgnoreCase(request.code()))) {
            throw new mg.udx.projet_gest.common.error.ApiException(
                    mg.udx.projet_gest.common.error.ErrorCode.CONFLICT,
                    "Ce code d'agence existe déjà.", Map.of("code", "Code déjà utilisé"));
        }
        AgencyEntity entity = new AgencyEntity();
        entity.setCode(request.code().trim().toUpperCase());
        entity.setName(request.name().trim());
        entity.setCity(request.city());
        entity.setActive(request.active());
        entity.setCreatedAt(Instant.now());
        return AgencyDto.from(agencies.save(entity));
    }

    @PutMapping("/agencies/{id}")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @Transactional
    public AgencyDto updateAgency(@PathVariable UUID id, @Valid @RequestBody AgencyRequest request) {
        AgencyEntity entity = agencies.findById(id)
                .filter(agency -> agency.getDeletedAt() == null)
                .orElseThrow(() -> new mg.udx.projet_gest.common.error.ApiException(
                        mg.udx.projet_gest.common.error.ErrorCode.NOT_FOUND, "Agence introuvable."));
        entity.setCode(request.code().trim().toUpperCase());
        entity.setName(request.name().trim());
        entity.setCity(request.city());
        entity.setActive(request.active());
        entity.setUpdatedAt(Instant.now());
        return AgencyDto.from(entity);
    }

    @DeleteMapping("/agencies/{id}")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deactivateAgency(@PathVariable UUID id) {
        AgencyEntity entity = agencies.findById(id)
                .orElseThrow(() -> new mg.udx.projet_gest.common.error.ApiException(
                        mg.udx.projet_gest.common.error.ErrorCode.NOT_FOUND, "Agence introuvable."));
        entity.setActive(false);
        entity.setDeletedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
    }

    // ----------------------------------------------------------------- services

    @GetMapping("/services")
    @Transactional(readOnly = true)
    public List<ServiceDto> listServices(@RequestParam(defaultValue = "false") boolean includeInactive) {
        return services.findAll().stream()
                .filter(service -> service.getDeletedAt() == null)
                .filter(service -> includeInactive || service.isActive())
                .sorted(Comparator.comparing(ServiceEntity::getName))
                .map(ServiceDto::from)
                .toList();
    }

    @PostMapping("/services")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public ServiceDto createService(@Valid @RequestBody ServiceRequest request) {
        ServiceEntity entity = new ServiceEntity();
        entity.setCode(request.code().trim().toUpperCase());
        entity.setName(request.name().trim());
        if (request.agencyId() != null) {
            entity.setAgency(agencies.findById(request.agencyId())
                    .orElseThrow(() -> new mg.udx.projet_gest.common.error.ApiException(
                            mg.udx.projet_gest.common.error.ErrorCode.NOT_FOUND, "Agence introuvable.")));
        }
        entity.setActive(request.active());
        entity.setCreatedAt(Instant.now());
        return ServiceDto.from(services.save(entity));
    }

    @PutMapping("/services/{id}")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @Transactional
    public ServiceDto updateService(@PathVariable UUID id, @Valid @RequestBody ServiceRequest request) {
        ServiceEntity entity = services.findById(id)
                .filter(service -> service.getDeletedAt() == null)
                .orElseThrow(() -> new mg.udx.projet_gest.common.error.ApiException(
                        mg.udx.projet_gest.common.error.ErrorCode.NOT_FOUND, "Service introuvable."));
        entity.setCode(request.code().trim().toUpperCase());
        entity.setName(request.name().trim());
        entity.setAgency(request.agencyId() == null ? null : agencies.findById(request.agencyId()).orElse(null));
        entity.setActive(request.active());
        entity.setUpdatedAt(Instant.now());
        return ServiceDto.from(entity);
    }

    @DeleteMapping("/services/{id}")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deactivateService(@PathVariable UUID id) {
        ServiceEntity entity = services.findById(id)
                .orElseThrow(() -> new mg.udx.projet_gest.common.error.ApiException(
                        mg.udx.projet_gest.common.error.ErrorCode.NOT_FOUND, "Service introuvable."));
        entity.setActive(false);
        entity.setDeletedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
    }

    // -------------------------------------------------------------------- DTO

    public record AgencyDto(UUID id, String code, String name, String city, boolean active) {
        public static AgencyDto from(AgencyEntity entity) {
            return new AgencyDto(entity.getId(), entity.getCode(), entity.getName(), entity.getCity(), entity.isActive());
        }
    }

    public record AgencyRequest(
            @NotBlank @Size(max = 20) String code,
            @NotBlank @Size(max = 120) String name,
            @Size(max = 80) String city,
            boolean active
    ) {
    }

    public record ServiceDto(UUID id, String code, String name, AgencyDto agency, boolean active) {
        public static ServiceDto from(ServiceEntity entity) {
            return new ServiceDto(entity.getId(), entity.getCode(), entity.getName(),
                    entity.getAgency() == null ? null : AgencyDto.from(entity.getAgency()), entity.isActive());
        }
    }

    public record ServiceRequest(
            @NotBlank @Size(max = 20) String code,
            @NotBlank @Size(max = 120) String name,
            UUID agencyId,
            Boolean active
    ) {
    }
}
