package mg.udx.projet_gest.catalog.supplier;

import mg.udx.projet_gest.catalog.category.CategoryEntity;
import mg.udx.projet_gest.catalog.category.CategoryService;
import mg.udx.projet_gest.catalog.dto.CatalogDtos.SupplierDto;
import mg.udx.projet_gest.catalog.dto.CatalogDtos.SupplierRequest;
import mg.udx.projet_gest.common.error.ApiException;
import mg.udx.projet_gest.common.error.ErrorCode;
import mg.udx.projet_gest.common.web.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

@Service
public class SupplierService {

    private final SupplierRepository suppliers;
    private final CategoryService categoryService;

    public SupplierService(SupplierRepository suppliers, CategoryService categoryService) {
        this.suppliers = suppliers;
        this.categoryService = categoryService;
    }

    @Transactional(readOnly = true)
    public PageResponse<SupplierDto> list(String q, UUID categoryId, Boolean active, int page, int size) {
        SupplierFilter filter = new SupplierFilter(q, categoryId, active);
        return PageResponse.of(
                suppliers.findAll(filter.toSpecification(), PageRequest.of(Math.max(page, 0),
                        Math.min(Math.max(size, 1), 100), Sort.by(Sort.Direction.ASC, "companyName"))),
                SupplierDto::from);
    }

    @Transactional(readOnly = true)
    public SupplierDto get(UUID id) {
        return SupplierDto.from(require(id));
    }

    @Transactional
    public SupplierDto create(SupplierRequest request) {
        SupplierEntity entity = new SupplierEntity();
        apply(entity, request);
        entity.setCreatedAt(Instant.now());
        return SupplierDto.from(suppliers.save(entity));
    }

    @Transactional
    public SupplierDto update(UUID id, SupplierRequest request) {
        SupplierEntity entity = require(id);
        apply(entity, request);
        entity.setUpdatedAt(Instant.now());
        return SupplierDto.from(entity);
    }

    @Transactional
    public void deactivate(UUID id) {
        SupplierEntity entity = require(id);
        entity.setActive(false);
        entity.setDeletedAt(Instant.now());
        entity.setUpdatedAt(Instant.now());
    }

    @Transactional(readOnly = true)
    public SupplierEntity require(UUID id) {
        return suppliers.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Fournisseur introuvable."));
    }

    private void apply(SupplierEntity entity, SupplierRequest request) {
        entity.setCompanyName(request.companyName().trim());
        entity.setAddress(request.address());
        entity.setPhone(request.phone());
        entity.setEmail(request.email());
        entity.setContactName(request.contactName());
        entity.setIdentificationNo(request.identificationNo());
        entity.setNotes(request.notes());
        entity.setActive(request.active());
        if (request.categoryIds() != null) {
            Set<CategoryEntity> categories = new HashSet<>();
            request.categoryIds().forEach(categoryId -> categories.add(categoryService.require(categoryId)));
            entity.setCategories(categories);
        }
    }
}
