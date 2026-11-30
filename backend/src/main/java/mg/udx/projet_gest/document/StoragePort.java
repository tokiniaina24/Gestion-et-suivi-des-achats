package mg.udx.projet_gest.document;

import java.io.InputStream;

/**
 * Abstraction du stockage binaire des pièces jointes.
 * L'implémentation locale écrit sous {@code app.storage.local-path} ;
 * une implémentation S3 peut être ajoutée sans toucher au service.
 */
public interface StoragePort {

    /** Écrit le flux et renvoie la clé de stockage (UUID + extension). */
    String store(InputStream content, String extension);

    InputStream read(String storageKey);

    void delete(String storageKey);
}
