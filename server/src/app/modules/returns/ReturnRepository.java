package app.modules.returns;

import app.shared.db.Database;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class ReturnRepository {
    record OrderItem(long orderId, long clothingId, int quantity,
                     String status, LocalDate rentalDate) { }

    Optional<OrderItem> lockOrderItem(Connection connection, long itemId) throws SQLException {
        String sql = "SELECT ro.order_id, ri.clothing_id, ri.quantity, ro.order_status, "
                + "ro.rental_date FROM rental_orders ro "
                + "JOIN rental_items ri ON ri.order_id = ro.order_id WHERE ri.rental_item_id = ? "
                + "FOR UPDATE OF ro, ri";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, itemId);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(new OrderItem(result.getLong(1),
                        result.getLong(2), result.getInt(3), result.getString(4),
                        result.getObject(5, LocalDate.class))) : Optional.empty();
            }
        }
    }

    void removeUnavailableStock(Connection connection, long clothingId, int quantity)
            throws SQLException {
        String sql = "UPDATE clothing_items SET stock_quantity = GREATEST(0, stock_quantity - ?) "
                + "WHERE clothing_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, quantity);
            statement.setLong(2, clothingId);
            statement.executeUpdate();
        }
    }

    ReturnRecord insert(Connection connection, long itemId, LocalDate date,
                        String condition, BigDecimal lateFee, BigDecimal damageFee) throws SQLException {
        String sql = "INSERT INTO return_records (rental_item_id, actual_return_date, item_condition, "
                + "late_fee, damage_fee) VALUES (?, ?, ?, ?, ?) RETURNING return_id, rental_item_id, "
                + "actual_return_date, item_condition, late_fee, damage_fee";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, itemId);
            statement.setObject(2, date);
            statement.setString(3, condition);
            statement.setBigDecimal(4, lateFee);
            statement.setBigDecimal(5, damageFee);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return map(result);
            }
        }
    }

    List<ReturnRecord> list(long orderId) throws SQLException {
        String sql = "SELECT rr.return_id, rr.rental_item_id, rr.actual_return_date, "
                + "rr.item_condition, rr.late_fee, rr.damage_fee FROM return_records rr "
                + "JOIN rental_items ri ON ri.rental_item_id = rr.rental_item_id "
                + "WHERE ri.order_id = ? ORDER BY rr.return_id";
        List<ReturnRecord> values = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) values.add(map(result));
            }
        }
        return values;
    }

    private ReturnRecord map(ResultSet result) throws SQLException {
        return new ReturnRecord(result.getLong(1), result.getLong(2),
                result.getObject(3, LocalDate.class), result.getString(4),
                result.getBigDecimal(5), result.getBigDecimal(6));
    }
}
