package app.modules.rental;

import app.shared.db.Database;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

final class RentalRepository {
    record Stock(long id, BigDecimal price, int quantity, boolean active) { }
    record DiscountValue(long id, BigDecimal percent) { }

    Optional<Stock> stock(Connection connection, long id) throws SQLException {
        String sql = "SELECT clothing_id, rental_price, stock_quantity, active "
                + "FROM clothing_items WHERE clothing_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(new Stock(result.getLong(1),
                        result.getBigDecimal(2), result.getInt(3), result.getBoolean(4)))
                        : Optional.empty();
            }
        }
    }

    boolean isCustomer(Connection connection, long userId) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM users WHERE user_id = ? AND role = 'CUSTOMER'")) {
            statement.setLong(1, userId);
            try (ResultSet result = statement.executeQuery()) { return result.next(); }
        }
    }

    Map<Long, Stock> lockStock(Connection connection, List<Long> ids) throws SQLException {
        String sql = "SELECT clothing_id, rental_price, stock_quantity, active FROM clothing_items "
                + "WHERE clothing_id IN (" + placeholders(ids.size()) + ") ORDER BY clothing_id FOR UPDATE";
        Map<Long, Stock> stock = new LinkedHashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < ids.size(); i++) statement.setLong(i + 1, ids.get(i));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    long id = result.getLong(1);
                    stock.put(id, new Stock(id, result.getBigDecimal(2),
                            result.getInt(3), result.getBoolean(4)));
                }
            }
        }
        return stock;
    }

    Map<Long, Integer> reserved(Connection connection, List<Long> ids, LocalDate start,
                                LocalDate end) throws SQLException {
        String sql = "SELECT ri.clothing_id, COALESCE(SUM(ri.quantity), 0) FROM rental_items ri "
                + "JOIN rental_orders ro ON ro.order_id = ri.order_id WHERE ri.clothing_id IN ("
                + placeholders(ids.size()) + ") AND ro.order_status IN ('PENDING', 'CONFIRMED') "
                + "AND ro.rental_date <= ? AND ro.expected_return_date >= ? GROUP BY ri.clothing_id";
        Map<Long, Integer> counts = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < ids.size(); i++) statement.setLong(i + 1, ids.get(i));
            statement.setObject(ids.size() + 1, end);
            statement.setObject(ids.size() + 2, start);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) counts.put(result.getLong(1), result.getInt(2));
            }
        }
        return counts;
    }

    Optional<DiscountValue> activeDiscount(Connection connection, String code) throws SQLException {
        String sql = "SELECT discount_id, discount_percent FROM discounts WHERE discount_code = ? "
                + "AND active = TRUE AND expiry_date >= CURRENT_DATE FOR SHARE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, code);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(new DiscountValue(result.getLong(1),
                        result.getBigDecimal(2))) : Optional.empty();
            }
        }
    }

    long insertOrder(Connection connection, long customerId, LocalDate start, LocalDate end,
                     Long discountId, BigDecimal total) throws SQLException {
        String sql = "INSERT INTO rental_orders (customer_id, rental_date, expected_return_date, "
                + "discount_id, total_price) VALUES (?, ?, ?, ?, ?) RETURNING order_id";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, customerId);
            statement.setObject(2, start);
            statement.setObject(3, end);
            if (discountId == null) statement.setNull(4, java.sql.Types.BIGINT);
            else statement.setLong(4, discountId);
            statement.setBigDecimal(5, total);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getLong(1);
            }
        }
    }

    void insertItems(Connection connection, long orderId, List<RentalSelection> selections,
                     Map<Long, Stock> stock) throws SQLException {
        String sql = "INSERT INTO rental_items (order_id, clothing_id, quantity, rental_price) "
                + "VALUES (?, ?, ?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (RentalSelection selection : selections) {
                statement.setLong(1, orderId);
                statement.setLong(2, selection.clothingId());
                statement.setInt(3, selection.quantity());
                statement.setBigDecimal(4, stock.get(selection.clothingId()).price());
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    Optional<RentalOrder> find(long id) throws SQLException {
        try (Connection connection = Database.getConnection()) { return find(connection, id); }
    }

    Optional<RentalOrder> find(Connection connection, long id) throws SQLException {
        String sql = "SELECT order_id, customer_id, rental_date, expected_return_date, discount_id, "
                + "total_price, deposit_amount, order_status FROM rental_orders WHERE order_id = ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) return Optional.empty();
                RentalOrder order = mapOrder(result, new ArrayList<>());
                return Optional.of(new RentalOrder(order.id(), order.customerId(), order.rentalDate(),
                        order.expectedReturnDate(), order.discountId(), order.totalPrice(),
                        order.depositAmount(), order.status(),
                        items(connection, List.of(id)).getOrDefault(id, List.of())));
            }
        }
    }

    List<RentalOrder> list(Long customerId) throws SQLException {
        String sql = "SELECT order_id, customer_id, rental_date, expected_return_date, discount_id, "
                + "total_price, deposit_amount, order_status FROM rental_orders "
                + (customerId == null ? "" : "WHERE customer_id = ? ") + "ORDER BY order_id DESC LIMIT 100";
        List<RentalOrder> orders = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            if (customerId != null) statement.setLong(1, customerId);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) orders.add(mapOrder(result, List.of()));
            }
            if (orders.isEmpty()) return orders;
            Map<Long, List<RentalItem>> items = items(connection,
                    orders.stream().map(RentalOrder::id).toList());
            return orders.stream().map(order -> new RentalOrder(order.id(), order.customerId(),
                    order.rentalDate(), order.expectedReturnDate(), order.discountId(),
                    order.totalPrice(), order.depositAmount(), order.status(),
                    items.getOrDefault(order.id(), List.of()))).toList();
        }
    }

    boolean changeStatus(long id, String from, String to, Long ownerId) throws SQLException {
        String sql = "UPDATE rental_orders SET order_status = ? WHERE order_id = ? "
                + "AND order_status = ?" + (ownerId == null ? "" : " AND customer_id = ?");
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, to);
            statement.setLong(2, id);
            statement.setString(3, from);
            if (ownerId != null) statement.setLong(4, ownerId);
            return statement.executeUpdate() == 1;
        }
    }

    void completeIfAllReturned(Connection connection, long orderId) throws SQLException {
        String sql = "UPDATE rental_orders SET order_status = 'COMPLETED' WHERE order_id = ? "
                + "AND order_status = 'CONFIRMED' AND NOT EXISTS (SELECT 1 FROM rental_items ri "
                + "LEFT JOIN return_records rr ON rr.rental_item_id = ri.rental_item_id "
                + "WHERE ri.order_id = ? AND rr.return_id IS NULL)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, orderId);
            statement.setLong(2, orderId);
            statement.executeUpdate();
        }
    }

    private Map<Long, List<RentalItem>> items(Connection connection, List<Long> ids) throws SQLException {
        String sql = "SELECT rental_item_id, order_id, clothing_id, quantity, rental_price FROM rental_items "
                + "WHERE order_id IN (" + placeholders(ids.size()) + ") ORDER BY rental_item_id";
        Map<Long, List<RentalItem>> byOrder = new HashMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < ids.size(); i++) statement.setLong(i + 1, ids.get(i));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) byOrder.computeIfAbsent(result.getLong(2), key -> new ArrayList<>())
                        .add(new RentalItem(result.getLong(1), result.getLong(3),
                                result.getInt(4), result.getBigDecimal(5)));
            }
        }
        return byOrder;
    }

    private RentalOrder mapOrder(ResultSet result, List<RentalItem> items) throws SQLException {
        long discount = result.getLong("discount_id");
        Long discountId = result.wasNull() ? null : discount;
        return new RentalOrder(result.getLong("order_id"), result.getLong("customer_id"),
                result.getObject("rental_date", LocalDate.class),
                result.getObject("expected_return_date", LocalDate.class),
                discountId,
                result.getBigDecimal("total_price"), result.getBigDecimal("deposit_amount"),
                result.getString("order_status"), items);
    }

    private String placeholders(int count) { return String.join(",", java.util.Collections.nCopies(count, "?")); }
}
