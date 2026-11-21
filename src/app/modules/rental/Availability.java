package app.modules.rental;

public record Availability(long clothingId, int stockQuantity, int reservedQuantity,
                           int availableQuantity) {
}
