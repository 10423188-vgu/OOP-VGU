package app.modules.catalog;

import java.math.BigDecimal;

public record ClothingItem(long id, long categoryId, String name, String size,
                           String color, BigDecimal rentalPrice, int stockQuantity,
                           boolean active) {
}
