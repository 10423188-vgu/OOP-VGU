package app.modules.catalog;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

public final class CatalogController {
    private final CatalogService service = new CatalogService();

    public List<Category> categories() throws SQLException { return service.categories(); }
    public Category createCategory(String name, String description) throws SQLException {
        return service.createCategory(name, description);
    }
    public Optional<Category> updateCategory(long id, String name, String description) throws SQLException {
        return service.updateCategory(id, name, description);
    }
    public List<ClothingItem> clothing(boolean includeInactive) throws SQLException {
        return service.clothing(includeInactive);
    }
    public Optional<ClothingItem> findClothing(long id, boolean includeInactive) throws SQLException {
        return service.findClothing(id, includeInactive);
    }
    public ClothingItem createClothing(long categoryId, String name, String size, String color,
                                       BigDecimal price, int stock) throws SQLException {
        return service.createClothing(categoryId, name, size, color, price, stock);
    }
    public Optional<ClothingItem> updateClothing(long id, long categoryId, String name, String size,
                                                 String color, BigDecimal price, int stock,
                                                 boolean active) throws SQLException {
        return service.updateClothing(id, categoryId, name, size, color, price, stock, active);
    }
}
