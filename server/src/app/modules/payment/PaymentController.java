package app.modules.payment;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

public final class PaymentController {
    private final PaymentService service = new PaymentService();
    public List<Payment> list(long orderId) throws SQLException { return service.list(orderId); }
    public Payment record(long orderId, BigDecimal amount, String method, String type) throws SQLException {
        return service.record(orderId, amount, method, type);
    }
}
