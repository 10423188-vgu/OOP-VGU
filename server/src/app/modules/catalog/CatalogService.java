package app.modules.catalog;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class CatalogService {
    private final CatalogRepository repository = new CatalogRepository();

    public List<Category> categories() throws SQLException {
        return repository.categories();
    }

    public Category createCategory(String name, String description) throws SQLException {
        return repository.createCategory(required(name, "name", 120), optional(description, 10_000));
    }

    public Optional<Category> updateCategory(long id, String name, String description) throws SQLException {
        if (id <= 0) throw new IllegalArgumentException("Invalid category id");
        return repository.updateCategory(id, required(name, "name", 120), optional(description, 10_000));
    }

    public List<ClothingItem> clothing(boolean includeInactive) throws SQLException {
        return repository.clothing(includeInactive);
    }

    public Optional<ClothingItem> findClothing(long id, boolean includeInactive) throws SQLException {
        return repository.findClothing(id).filter(item -> includeInactive || item.active());
    }

    public ClothingItem createClothing(long categoryId, String name, String size, String color,
                                       BigDecimal price, int stock) throws SQLException {
        validateItem(categoryId, name, size, color, price, stock);
        return repository.createClothing(categoryId, name.strip(), size.strip(), color.strip(), price, stock);
    }

    public Optional<ClothingItem> updateClothing(long id, long categoryId, String name, String size,
                                                 String color, BigDecimal price, int stock,
                                                 boolean active) throws SQLException {
        if (id <= 0) throw new IllegalArgumentException("Invalid clothing id");
        validateItem(categoryId, name, size, color, price, stock);
        return repository.updateClothing(id, categoryId, name.strip(), size.strip(), color.strip(),
                price, stock, active);
    }

    private void validateItem(long categoryId, String name, String size, String color,
                              BigDecimal price, int stock) {
        if (categoryId <= 0 || price == null || price.signum() < 0 || price.scale() > 2
                || price.precision() > 12 || stock < 0) {
            throw new IllegalArgumentException("Invalid category, price or stock");
        }
        required(name, "name", 150);
        required(size, "size", 30);
        required(color, "color", 50);
    }

    private String required(String value, String field, int max) {
        if (value == null || value.isBlank() || value.strip().length() > max) {
            throw new IllegalArgumentException("Invalid " + field);
        }
        return value.strip();
    }

    private String optional(String value, int max) {
        if (value == null || value.isBlank()) return null;
        if (value.strip().length() > max) throw new IllegalArgumentException("Description is too long");
        return value.strip();
    }
}
