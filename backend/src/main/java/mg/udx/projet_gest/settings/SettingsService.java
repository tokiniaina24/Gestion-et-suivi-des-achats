package mg.udx.projet_gest.settings;

import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.identity.user.UserRepository;
import mg.udx.projet_gest.security.SecurityUtils;
import mg.udx.projet_gest.settings.dto.SettingDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Paramétrage applicatif (FR-AD1). Les valeurs sont lues à chaque appel :
 * un changement prend effet immédiatement, sans redémarrage ni cache à invalider.
 */
@Service
public class SettingsService {

    public static final String WORKFLOW_SINGLE_LEVEL_MAX_AMOUNT = "workflow.single_level_max_amount";
    public static final String WORKFLOW_LEVELS_ABOVE_THRESHOLD = "workflow.levels_above_threshold";
    public static final String NOTIFICATIONS_IN_APP_ENABLED = "notifications.in_app_enabled";
    public static final String DOCUMENTS_MAX_SIZE_MB = "documents.max_size_mb";

    private static final BigDecimal DEFAULT_THRESHOLD = new BigDecimal("5000000");
    private static final BigDecimal DEFAULT_LEVELS = new BigDecimal("2");
    private static final BigDecimal DEFAULT_MAX_MB = new BigDecimal("10");

    private final AppSettingRepository settings;
    private final UserRepository users;

    public SettingsService(AppSettingRepository settings, UserRepository users) {
        this.settings = settings;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<SettingDto> list() {
        return settings.findAllByOrderByCategoryAscPositionAsc().stream()
                .map(entity -> SettingDto.from(entity, emailOf(entity.getUpdatedBy())))
                .toList();
    }

    @Transactional
    public SettingDto update(String key, String rawValue) {
        AppSettingEntity entity = settings.findById(key)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Paramètre inconnu : " + key + "."));
        entity.setValue(normalize(entity, rawValue));
        entity.setUpdatedAt(Instant.now());
        entity.setUpdatedBy(SecurityUtils.currentUserId());
        settings.save(entity);
        return SettingDto.from(entity, emailOf(entity.getUpdatedBy()));
    }

    // --------------------------------------------------------------- lectures typées

    /** Nombre de niveaux de validation exigés pour un montant donné. */
    @Transactional(readOnly = true)
    public int workflowLevels(BigDecimal amount) {
        if (amount == null) {
            return 1;
        }
        if (amount.compareTo(decimal(WORKFLOW_SINGLE_LEVEL_MAX_AMOUNT, DEFAULT_THRESHOLD)) <= 0) {
            return 1;
        }
        return decimal(WORKFLOW_LEVELS_ABOVE_THRESHOLD, DEFAULT_LEVELS).intValue();
    }

    /** Notifications in-app activées (interrupteur global). */
    @Transactional(readOnly = true)
    public boolean notificationsEnabled() {
        return settings.findById(NOTIFICATIONS_IN_APP_ENABLED)
                .map(entity -> Boolean.parseBoolean(entity.getValue()))
                .orElse(true);
    }

    /** Plafond d'une pièce jointe, en octets. */
    @Transactional(readOnly = true)
    public long maxDocumentSizeBytes() {
        return decimal(DOCUMENTS_MAX_SIZE_MB, DEFAULT_MAX_MB).longValue() * 1024L * 1024L;
    }

    // ------------------------------------------------------------------ validation

    private String normalize(AppSettingEntity entity, String rawValue) {
        String value = rawValue == null ? "" : rawValue.trim();
        switch (entity.getValueType()) {
            case "NUMBER" -> {
                BigDecimal number;
                try {
                    number = new BigDecimal(value);
                } catch (NumberFormatException e) {
                    throw invalid("Valeur numérique attendue.");
                }
                switch (entity.getKey()) {
                    case WORKFLOW_SINGLE_LEVEL_MAX_AMOUNT -> require(number.signum() >= 0, "Le seuil doit être positif ou nul.");
                    case WORKFLOW_LEVELS_ABOVE_THRESHOLD -> {
                        require(number.stripTrailingZeros().scale() <= 0, "Le nombre de niveaux doit être entier.");
                        require(number.compareTo(BigDecimal.ONE) >= 0
                                && number.compareTo(new BigDecimal("3")) <= 0, "Le nombre de niveaux va de 1 à 3.");
                    }
                    case DOCUMENTS_MAX_SIZE_MB -> {
                        require(number.stripTrailingZeros().scale() <= 0, "La taille doit être entière.");
                        require(number.compareTo(BigDecimal.ONE) >= 0
                                && number.compareTo(new BigDecimal("50")) <= 0, "La taille va de 1 à 50 Mo.");
                    }
                    default -> {
                    }
                }
                return number.stripTrailingZeros().toPlainString();
            }
            case "BOOLEAN" -> {
                String lower = value.toLowerCase();
                if (!lower.equals("true") && !lower.equals("false")) {
                    throw invalid("Valeur booléenne attendue (true ou false).");
                }
                return lower;
            }
            default -> {
                if (value.isEmpty()) {
                    throw invalid("Valeur obligatoire.");
                }
                return value;
            }
        }
    }

    private void require(boolean condition, String message) {
        if (!condition) {
            throw invalid(message);
        }
    }

    private ApiException invalid(String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, message, Map.of("value", message));
    }

    private BigDecimal decimal(String key, BigDecimal fallback) {
        return settings.findById(key)
                .map(entity -> {
                    try {
                        return new BigDecimal(entity.getValue());
                    } catch (NumberFormatException e) {
                        return fallback;
                    }
                })
                .orElse(fallback);
    }

    private String emailOf(java.util.UUID userId) {
        if (userId == null) {
            return null;
        }
        return users.findByIdAndDeletedAtIsNull(userId).map(user -> user.getEmail()).orElse(null);
    }
}
