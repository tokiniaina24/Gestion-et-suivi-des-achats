package mg.udx.projet_gest.common.error;

import org.springframework.http.HttpStatus;

/**
 * Codes d'erreur métier stables, exposés tels quels dans les réponses
 * {@code application/problem+json}. Le front s'appuie sur ces codes, jamais
 * sur le texte du message (cf. docs/specs/05-api-rest.md §5.2).
 */
public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "Requête invalide"),
    AUTHENTICATION_FAILED(HttpStatus.UNAUTHORIZED, "Authentification refusée"),
    TOKEN_EXPIRED(HttpStatus.UNAUTHORIZED, "Session expirée"),
    ACCESS_DENIED(HttpStatus.FORBIDDEN, "Accès refusé"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "Ressource introuvable"),
    CONFLICT(HttpStatus.CONFLICT, "Conflit de données"),
    INVALID_STATE_TRANSITION(HttpStatus.CONFLICT, "Transition d'état interdite"),
    DUPLICATE_QUOTE(HttpStatus.CONFLICT, "Devis en doublon"),
    RECEPTION_EXCEDENTAIRE(HttpStatus.UNPROCESSABLE_CONTENT, "Quantité reçue supérieure au restant"),
    BUDGET_EXCEEDED(HttpStatus.UNPROCESSABLE_CONTENT, "Budget estimatif dépassé"),
    SELF_VALIDATION(HttpStatus.UNPROCESSABLE_CONTENT, "Validation de sa propre demande"),
    LAST_ADMIN(HttpStatus.UNPROCESSABLE_CONTENT, "Dernier administrateur actif"),
    UNSUPPORTED_FILE_TYPE(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Type de fichier non autorisé"),
    TOO_MANY_REQUESTS(HttpStatus.TOO_MANY_REQUESTS, "Trop de requêtes"),
    FILE_TOO_LARGE(HttpStatus.PAYLOAD_TOO_LARGE, "Fichier trop volumineux"),
    INTERNAL_ERROR(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur interne");

    private final HttpStatus status;
    private final String defaultTitle;

    ErrorCode(HttpStatus status, String defaultTitle) {
        this.status = status;
        this.defaultTitle = defaultTitle;
    }

    public HttpStatus status() {
        return status;
    }

    public String defaultTitle() {
        return defaultTitle;
    }
}
