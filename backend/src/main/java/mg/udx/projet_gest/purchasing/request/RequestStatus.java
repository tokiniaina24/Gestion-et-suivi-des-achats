package mg.udx.projet_gest.purchasing.request;

/** Cycle de vie de la demande (docs/specs/03-roles-workflows.md §3.3). */
public enum RequestStatus {
    BROUILLON,
    SOUMISE,
    EN_ATTENTE_VALIDATION,
    VALIDEE,
    REJETEE,
    CONSULTATION_FOURNISSEURS,
    DEVIS_RECUS,
    FOURNISSEUR_RETENU,
    COMMANDE_PASSEE,
    RECEPTIONNEE,
    AFFECTEE,
    CLOTUREE,
    ANNULEE;

    public boolean isDraft() {
        return this == BROUILLON;
    }

    public boolean isPendingValidation() {
        return this == SOUMISE || this == EN_ATTENTE_VALIDATION;
    }
}
