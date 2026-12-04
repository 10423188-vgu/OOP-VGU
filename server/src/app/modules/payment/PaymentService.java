package app.modules.payment;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;

public final class PaymentService {
    private static final Set<String> TYPES = Set.of("RENTAL", "DEPOSIT", "DEPOSIT_REFUND", "FEE");
    private static final Set<String> METHODS = Set.of("CASH", "BANK_TRANSFER");
    private final PaymentRepository repository = new PaymentRepository();

    public List<Payment> list(long orderId) throws SQLException {
        if (orderId <= 0) throw new IllegalArgumentException("Invalid order id");
        return repository.list(orderId);
    }

    public Payment record(long orderId, BigDecimal amount, String method, String type) throws SQLException {
        if (orderId <= 0 || amount == null || amount.signum() <= 0 || amount.scale() > 2
                || amount.precision() > 12 || method == null || type == null
                || !METHODS.contains(method) || !TYPES.contains(type)) {
            throw new IllegalArgumentException("Invalid payment");
        }
        return repository.record(orderId, amount, method, type);
    }
}
