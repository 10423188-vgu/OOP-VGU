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
                + "payment_status) VALUES (?, ?, ?, ?, 'PAID') RETURNING payment_id, order_id, "
                + "amount, payment_date, payment_method, payment_type, payment_status";
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                BigDecimal total;
                String status;
                try (PreparedStatement order = connection.prepareStatement(
                        "SELECT total_price, order_status FROM rental_orders WHERE order_id = ? FOR UPDATE")) {
                    order.setLong(1, orderId);
                    try (ResultSet result = order.executeQuery()) {
                        if (!result.next()) throw new IllegalStateException("Order does not exist");
                        total = result.getBigDecimal(1);
                        status = result.getString(2);
                    }
                }
                if (!"CONFIRMED".equals(status) && !"COMPLETED".equals(status)) {
                    throw new IllegalStateException("Order cannot accept a payment");
                }
                BigDecimal paid = paid(connection, orderId, type);
                BigDecimal limit = switch (type) {
                    case "RENTAL" -> total;
                    case "FEE" -> returnFees(connection, orderId);
                    case "DEPOSIT" -> {
                        if (!"CONFIRMED".equals(status)) {
                            throw new IllegalStateException("Deposit can only be collected before return");
                        }
                        yield null;
                    }
                    case "DEPOSIT_REFUND" -> {
                        if (!"COMPLETED".equals(status)) {
                            throw new IllegalStateException("Deposit can only be refunded after return");
                        }
                        yield paid(connection, orderId, "DEPOSIT");
                    }
                    default -> throw new IllegalArgumentException("Invalid payment type");
                };
                if (limit != null && paid.add(amount).compareTo(limit) > 0) {
                    throw new IllegalStateException("Payment exceeds the remaining amount");
                }
                Payment created;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setLong(1, orderId);
                    statement.setBigDecimal(2, amount);
                    statement.setString(3, method);
                    statement.setString(4, type);
                    try (ResultSet result = statement.executeQuery()) {
                        result.next();
                        created = map(result);
                    }
                }
                if ("DEPOSIT".equals(type)) {
                    try (PreparedStatement update = connection.prepareStatement(
                            "UPDATE rental_orders SET deposit_amount = deposit_amount + ? WHERE order_id = ?")) {
                        update.setBigDecimal(1, amount);
                        update.setLong(2, orderId);
                        update.executeUpdate();
                    }
                }
                connection.commit();
                return created;
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    private BigDecimal paid(Connection connection, long orderId, String type) throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM payments WHERE order_id = ? "
                + "AND payment_type = ? AND payment_status = 'PAID'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setString(2, type);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getBigDecimal(1);
            }
        }
    }

    private BigDecimal returnFees(Connection connection, long orderId) throws SQLException {
        String sql = "SELECT COALESCE(SUM(rr.late_fee + rr.damage_fee), 0) "
                + "FROM return_records rr JOIN rental_items ri ON ri.rental_item_id = rr.rental_item_id "
                + "WHERE ri.order_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getBigDecimal(1);
            }
        }
    }

    private Payment map(ResultSet result) throws SQLException {
        return new Payment(result.getLong(1), result.getLong(2), result.getBigDecimal(3),
                result.getObject(4, java.time.OffsetDateTime.class), result.getString(5),
                result.getString(6), result.getString(7));
    }
}
