package app.modules.discount;

import java.math.BigDecimal;
import java.time.LocalDate;

public record Discount(long id, String code, BigDecimal percent,
                       LocalDate expiryDate, boolean active) {
}
