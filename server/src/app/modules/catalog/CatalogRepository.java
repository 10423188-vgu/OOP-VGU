package app.modules.catalog;

import app.shared.db.Database;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.TreeMap;
import java.time.LocalDate;

final class CatalogRepository {
    List<Category> categories() throws SQLException {
        String sql = "SELECT category_id, category_name, description FROM categories ORDER BY category_name";
        List<Category> categories = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                categories.add(new Category(result.getLong(1), result.getString(2), result.getString(3)));
            }
        }
        return categories;
    }

    Category createCategory(String name, String description) throws SQLException {
        String sql = "INSERT INTO categories (category_name, description) VALUES (?, ?) "
                + "RETURNING category_id, category_name, description";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, description);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return new Category(result.getLong(1), result.getString(2), result.getString(3));
            }
        }
    }

    Optional<Category> updateCategory(long id, String name, String description) throws SQLException {
        String sql = "UPDATE categories SET category_name = ?, description = ? WHERE category_id = ? "
                + "RETURNING category_id, category_name, description";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, name);
            statement.setString(2, description);
            statement.setLong(3, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(new Category(result.getLong(1),
                        result.getString(2), result.getString(3))) : Optional.empty();
            }
        }
    }

    List<ClothingItem> clothing(boolean includeInactive) throws SQLException {
        String sql = "SELECT clothing_id, category_id, name, size, color, rental_price, "
                + "stock_quantity, active FROM clothing_items "
                + (includeInactive ? "" : "WHERE active = TRUE ") + "ORDER BY clothing_id";
        List<ClothingItem> items = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                items.add(mapItem(result));
            }
        }
        return items;
    }

    Optional<ClothingItem> findClothing(long id) throws SQLException {
        String sql = "SELECT clothing_id, category_id, name, size, color, rental_price, "
                + "stock_quantity, active FROM clothing_items WHERE clothing_id = ?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapItem(result)) : Optional.empty();
            }
        }
    }

    ClothingItem createClothing(long categoryId, String name, String size, String color,
                                BigDecimal price, int stock) throws SQLException {
        String sql = "INSERT INTO clothing_items (category_id, name, size, color, rental_price, stock_quantity) "
                + "VALUES (?, ?, ?, ?, ?, ?) RETURNING clothing_id, category_id, name, size, "
                + "color, rental_price, stock_quantity, active";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            setItemFields(statement, categoryId, name, size, color, price, stock);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return mapItem(result);
            }
        }
    }

    Optional<ClothingItem> updateClothing(long id, long categoryId, String name, String size,
                                          String color, BigDecimal price, int stock,
                                          boolean active) throws SQLException {
        String sql = "UPDATE clothing_items SET category_id=?, name=?, size=?, color=?, "
                + "rental_price=?, stock_quantity=?, active=? WHERE clothing_id=? "
                + "RETURNING clothing_id, category_id, name, size, color, rental_price, stock_quantity, active";
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (!lockClothing(connection, id)) {
                    connection.rollback();
                    return Optional.empty();
                }
                if (stock < peakReserved(connection, id)) {
                    throw new IllegalStateException("Stock is below existing overlapping reservations");
                }
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    setItemFields(statement, categoryId, name, size, color, price, stock);
                    statement.setBoolean(7, active);
                    statement.setLong(8, id);
                    try (ResultSet result = statement.executeQuery()) {
                        result.next();
                        ClothingItem updated = mapItem(result);
                        connection.commit();
                        return Optional.of(updated);
                    }
                }
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    private boolean lockClothing(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT clothing_id FROM clothing_items WHERE clothing_id = ? FOR UPDATE")) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) { return result.next(); }
        }
    }

    private int peakReserved(Connection connection, long id) throws SQLException {
        String sql = "SELECT ro.rental_date, ro.expected_return_date, ri.quantity, "
                + "ro.order_status FROM rental_items ri "
                + "JOIN rental_orders ro ON ro.order_id = ri.order_id "
                + "LEFT JOIN return_records rr ON rr.rental_item_id = ri.rental_item_id "
                + "WHERE ri.clothing_id = ? AND (ro.order_status = 'PENDING' OR "
                + "(ro.order_status = 'CONFIRMED' AND rr.return_id IS NULL))";
        TreeMap<LocalDate, Integer> changes = new TreeMap<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    LocalDate start = result.getObject(1, LocalDate.class);
                    LocalDate afterEnd = result.getObject(2, LocalDate.class).plusDays(1);
                    int quantity = result.getInt(3);
                    changes.merge(start, quantity, Integer::sum);
                    if ("PENDING".equals(result.getString(4))) {
                        changes.merge(afterEnd, -quantity, Integer::sum);
                    }
                }
            }
        }
        int current = 0;
        int peak = 0;
        for (int change : changes.values()) {
            current += change;
            peak = Math.max(peak, current);
        }
        return peak;
    }

    private void setItemFields(PreparedStatement statement, long categoryId, String name,
                               String size, String color, BigDecimal price, int stock) throws SQLException {
        statement.setLong(1, categoryId);
        statement.setString(2, name);
        statement.setString(3, size);
        statement.setString(4, color);
        statement.setBigDecimal(5, price);
        statement.setInt(6, stock);
    }

    private ClothingItem mapItem(ResultSet result) throws SQLException {
        return new ClothingItem(result.getLong("clothing_id"), result.getLong("category_id"),
                result.getString("name"), result.getString("size"), result.getString("color"),
                result.getBigDecimal("rental_price"), result.getInt("stock_quantity"),
                result.getBoolean("active"));
    }
}
