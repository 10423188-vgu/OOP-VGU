package app.modules.payment;

import java.math.BigDecimal;
import java.time.OffsetDateTime;

public record Payment(long id, long orderId, BigDecimal amount, OffsetDateTime paymentDate,
                      String method, String type, String status) {
}
