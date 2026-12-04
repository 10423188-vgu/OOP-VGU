package app.modules.rental;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record RentalOrder(long id, long customerId, LocalDate rentalDate,
                          LocalDate expectedReturnDate, Long discountId,
                          BigDecimal totalPrice, BigDecimal depositAmount,
                          String status, List<RentalItem> items) {
}
