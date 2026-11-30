package mg.udx.projet_gest.settings.dto;

import mg.udx.projet_gest.settings.AppSettingEntity;

import java.time.Instant;

/** Paramètre exposé à l'administration : jamais de secret, seulement des valeurs d'exploitation. */
public record SettingDto(
        String key,
        String value,
        String type,
        String category,
        String label,
        String description,
        Instant updatedAt,
        String updatedBy
) {
    public static SettingDto from(AppSettingEntity entity, String updatedByLabel) {
        return new SettingDto(entity.getKey(), entity.getValue(), entity.getValueType(), entity.getCategory(),
                entity.getLabel(), entity.getDescription(), entity.getUpdatedAt(), updatedByLabel);
    }
}
