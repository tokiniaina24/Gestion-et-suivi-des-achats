package mg.udx.projet_gest.catalog.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import mg.udx.projet_gest.catalog.category.CategoryEntity;
import mg.udx.projet_gest.catalog.item.ItemEntity;
import mg.udx.projet_gest.catalog.supplier.SupplierEntity;

import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class CatalogDtos {

    private CatalogDtos() {
    }

    // ---------------------------------------------------------------- catégories

    public record CategoryDto(UUID id, String code, String label, int position, boolean active) {
        public static CategoryDto from(CategoryEntity entity) {
            return new CategoryDto(entity.getId(), entity.getCode(), entity.getLabel(),
                    entity.getPosition(), entity.isActive());
        }
    }

    public record CategoryRequest(
            @NotBlank @Size(max = 20) String code,
            @NotBlank @Size(max = 80) String label,
            int position,
            boolean active
    ) {
    }

    // ------------------------------------------------------------------- articles

    public record ItemDto(UUID id, String code, String label, String unit, boolean active, CategoryDto category) {
        public static ItemDto from(ItemEntity entity) {
            return new ItemDto(entity.getId(), entity.getCode(), entity.getLabel(), entity.getUnit(),
                    entity.isActive(), CategoryDto.from(entity.getCategory()));
        }
    }

    public record ItemRequest(
            @NotBlank @Size(max = 30) String code,
            @NotBlank @Size(max = 160) String label,
            @NotBlank @Size(max = 20) String unit,
            UUID categoryId,
            boolean active
    ) {
    }

    // ---------------------------------------------------------------- fournisseurs

    public record SupplierDto(
            UUID id,
            String companyName,
            String address,
            String phone,
            String email,
            String contactName,
            String identificationNo,
            String notes,
            boolean active,
            List<CategoryDto> categories
    ) {
        public static SupplierDto from(SupplierEntity entity) {
            return new SupplierDto(entity.getId(), entity.getCompanyName(), entity.getAddress(),
                    entity.getPhone(), entity.getEmail(), entity.getContactName(),
                    entity.getIdentificationNo(), entity.getNotes(), entity.isActive(),
                    entity.getCategories().stream()
                            .sorted(Comparator.comparing(CategoryEntity::getPosition))
                            .map(CategoryDto::from)
                            .toList());
        }
    }

    public record SupplierRequest(
            @NotBlank @Size(max = 160) String companyName,
            @Size(max = 255) String address,
            @Size(max = 30) String phone,
            @Email @Size(max = 160) String email,
            @Size(max = 120) String contactName,
            @Size(max = 40) String identificationNo,
            @Size(max = 2000) String notes,
            Set<UUID> categoryIds,
            boolean active
    ) {
    }
}
