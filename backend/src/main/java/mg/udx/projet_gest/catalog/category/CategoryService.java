package mg.udx.projet_gest.catalog.category;

import mg.udx.projet_gest.catalog.dto.CatalogDtos.CategoryDto;
import mg.udx.projet_gest.catalog.dto.CatalogDtos.CategoryRequest;
import mg.udx.projet_gest.catalog.item.ItemRepository;
import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
public class CategoryService {

    private final CategoryRepository categories;
    private final ItemRepository items;

    public CategoryService(CategoryRepository categories, ItemRepository items) {
        this.categories = categories;
        this.items = items;
    }

    @Transactional(readOnly = true)
    public List<CategoryDto> list(boolean includeInactive) {
        return categories.findAllByDeletedAtIsNullOrderByPositionAsc().stream()
                .filter(category -> includeInactive || category.isActive())
                .map(CategoryDto::from)
                .toList();
    }

    @Transactional
    public CategoryDto create(CategoryRequest request) {
        if (categories.existsByCodeIgnoreCase(request.code())) {
            throw new ApiException(ErrorCode.CONFLICT, "Ce code de catégorie existe déjà.",
                    Map.of("code", "Code déjà utilisé"));
        }
        CategoryEntity entity = new CategoryEntity();
        entity.setCode(request.code().trim().toUpperCase());
        entity.setLabel(request.label().trim());
        entity.setPosition(request.position());
        entity.setActive(request.active());
        entity.setCreatedAt(Instant.now());
        return CategoryDto.from(categories.save(entity));
    }

    @Transactional
    public CategoryDto update(UUID id, CategoryRequest request) {
        CategoryEntity entity = require(id);
        if (!entity.getCode().equalsIgnoreCase(request.code()) && categories.existsByCodeIgnoreCase(request.code())) {
            throw new ApiException(ErrorCode.CONFLICT, "Ce code de catégorie existe déjà.",
                    Map.of("code", "Code déjà utilisé"));
        }
        entity.setCode(request.code().trim().toUpperCase());
        entity.setLabel(request.label().trim());
        entity.setPosition(request.position());
        entity.setActive(request.active());
        entity.setUpdatedAt(Instant.now());
        return CategoryDto.from(entity);
    }

    /** Suppression logique ; les articles rattachés restent lisibles dans l'historique. */
    @Transactional
    public void deactivate(UUID id) {
        CategoryEntity entity = require(id);
        if (items.countByCategoryIdAndDeletedAtIsNull(id) > 0) {
            throw new ApiException(ErrorCode.CONFLICT,
                    "Cette catégorie contient des articles : désactivez-la au lieu de la supprimer.");
        }
        entity.setActive(false);
        entity.setDeletedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
    }

    @Transactional(readOnly = true)
    public CategoryEntity require(UUID id) {
        return categories.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Catégorie introuvable."));
    }
}
