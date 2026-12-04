package app.modules.rental;

import java.math.BigDecimal;

public record RentalItem(long id, long clothingId, int quantity, BigDecimal rentalPrice) {
}
