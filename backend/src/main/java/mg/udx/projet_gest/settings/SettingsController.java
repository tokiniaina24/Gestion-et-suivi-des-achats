package mg.udx.projet_gest.settings;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import mg.udx.projet_gest.settings.dto.SettingDto;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Paramétrage : lecture et écriture réservées à l'administrateur (FR-AD1). */
@RestController
@RequestMapping("/api/v1/settings")
public class SettingsController {

    private final SettingsService settings;

    public SettingsController(SettingsService settings) {
        this.settings = settings;
    }

    @GetMapping
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    public List<SettingDto> list() {
        return settings.list();
    }

    @PutMapping("/{key}")
    @PreAuthorize("hasRole('ADMINISTRATEUR')")
    public SettingDto update(@PathVariable String key, @Valid @RequestBody UpdateRequest request) {
        return settings.update(key, request.value());
    }

    public record UpdateRequest(@NotBlank String value) {
    }
}
