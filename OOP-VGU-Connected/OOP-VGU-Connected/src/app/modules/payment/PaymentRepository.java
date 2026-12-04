package app.modules.payment;

import app.shared.db.Database;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

final class PaymentRepository {
    List<Payment> list(long orderId) throws SQLException {
        String sql = "SELECT payment_id, order_id, amount, payment_date, payment_method, "
                + "payment_type, payment_status FROM payments WHERE order_id = ? ORDER BY payment_id";
        List<Payment> values = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) values.add(map(result));
            }
        }
        return values;
    }

    Payment record(long orderId, BigDecimal amount, String method, String type) throws SQLException {
        String sql = "INSERT INTO payments (order_id, amount, payment_method, payment_type, "
                + "payment_status) SELECT order_id, ?, ?, ?, 'PAID' FROM rental_orders "
                + "WHERE order_id = ? AND order_status IN ('CONFIRMED', 'COMPLETED') "
                + "RETURNING payment_id, order_id, "
                + "amount, payment_date, payment_method, payment_type, payment_status";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, amount);
            statement.setString(2, method);
            statement.setString(3, type);
            statement.setLong(4, orderId);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) throw new IllegalStateException("Order cannot accept a payment");
                return map(result);
            }
        }
    }

    private Payment map(ResultSet result) throws SQLException {
        return new Payment(result.getLong(1), result.getLong(2), result.getBigDecimal(3),
                result.getObject(4, java.time.OffsetDateTime.class), result.getString(5),
                result.getString(6), result.getString(7));
    }
}
