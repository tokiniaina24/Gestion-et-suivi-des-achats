package mg.udx.projet_gest.catalog.item;

import mg.udx.projet_gest.catalog.category.CategoryService;
import mg.udx.projet_gest.catalog.dto.CatalogDtos.ItemDto;
import mg.udx.projet_gest.catalog.dto.CatalogDtos.ItemRequest;
import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.common.web.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class ItemService {

    private final ItemRepository items;
    private final CategoryService categoryService;

    public ItemService(ItemRepository items, CategoryService categoryService) {
        this.items = items;
        this.categoryService = categoryService;
    }

    @Transactional(readOnly = true)
    public PageResponse<ItemDto> list(String q, UUID categoryId, Boolean active, int page, int size) {
        ItemFilter filter = new ItemFilter(q, categoryId, active);
        return PageResponse.of(
                items.findAll(filter.toSpecification(), PageRequest.of(Math.max(page, 0), clamp(size),
                        Sort.by(Sort.Direction.ASC, "label"))),
                ItemDto::from);
    }

    @Transactional
    public ItemDto create(ItemRequest request) {
        if (items.existsByCodeIgnoreCase(request.code())) {
            throw new ApiException(ErrorCode.CONFLICT, "Ce code d'article existe déjà.",
                    Map.of("code", "Code déjà utilisé"));
        }
        ItemEntity entity = new ItemEntity();
        entity.setCategory(categoryService.require(request.categoryId()));
        entity.setCode(request.code().trim().toUpperCase());
        entity.setLabel(request.label().trim());
        entity.setUnit(request.unit().trim().toUpperCase());
        entity.setActive(request.active());
        entity.setCreatedAt(Instant.now());
        return ItemDto.from(items.save(entity));
    }

    @Transactional
    public ItemDto update(UUID id, ItemRequest request) {
        ItemEntity entity = require(id);
        if (!entity.getCode().equalsIgnoreCase(request.code()) && items.existsByCodeIgnoreCase(request.code())) {
            throw new ApiException(ErrorCode.CONFLICT, "Ce code d'article existe déjà.",
                    Map.of("code", "Code déjà utilisé"));
        }
        entity.setCategory(categoryService.require(request.categoryId()));
        entity.setCode(request.code().trim().toUpperCase());
        entity.setLabel(request.label().trim());
        entity.setUnit(request.unit().trim().toUpperCase());
        entity.setActive(request.active());
        entity.setUpdatedAt(Instant.now());
        return ItemDto.from(entity);
    }

    @Transactional
    public void deactivate(UUID id) {
        ItemEntity entity = require(id);
        entity.setActive(false);
        entity.setDeletedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
    }

    @Transactional(readOnly = true)
    public ItemEntity require(UUID id) {
        return items.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Article introuvable."));
    }

    private static int clamp(int size) {
        return Math.min(Math.max(size, 1), 100);
    }
}
