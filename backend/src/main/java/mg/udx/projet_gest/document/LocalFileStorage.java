package mg.udx.projet_gest.document;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

/** Stockage local sur disque (profil de démonstration). */
@Component
public class LocalFileStorage implements StoragePort {

    private final Path root;

    public LocalFileStorage(@Value("${app.storage.local-path:./storage}") String localPath) {
        this.root = Path.of(localPath).toAbsolutePath().normalize();
    }

    @Override
    public String store(InputStream content, String extension) {
        String key = UUID.randomUUID() + (extension == null || extension.isBlank() ? "" : "." + extension);
        try {
            Files.createDirectories(root);
            Files.copy(content, root.resolve(key), StandardCopyOption.REPLACE_EXISTING);
            return key;
        } catch (IOException e) {
            throw new IllegalStateException("Écriture du document impossible", e);
        }
    }

    @Override
    public InputStream read(String storageKey) {
        try {
            return Files.newInputStream(root.resolve(storageKey));
        } catch (IOException e) {
            throw new IllegalStateException("Document introuvable sur le disque", e);
        }
    }

    @Override
    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(root.resolve(storageKey));
        } catch (IOException e) {
            throw new IllegalStateException("Suppression du document impossible", e);
        }
    }
}
