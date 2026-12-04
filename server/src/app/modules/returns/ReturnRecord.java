package app.modules.returns;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ReturnRecord(long id, long rentalItemId, LocalDate actualReturnDate,
                           String condition, BigDecimal lateFee, BigDecimal damageFee) {
}
