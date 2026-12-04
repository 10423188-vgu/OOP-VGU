package app.modules.discount;

import app.shared.db.Database;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

final class DiscountRepository {
    List<Discount> list() throws SQLException {
        String sql = "SELECT discount_id, discount_code, discount_percent, expiry_date, active "
                + "FROM discounts ORDER BY discount_id";
        List<Discount> values = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) values.add(map(result));
        }
        return values;
    }

    Discount create(String code, BigDecimal percent, java.time.LocalDate expiryDate) throws SQLException {
        String sql = "INSERT INTO discounts (discount_code, discount_percent, expiry_date) "
                + "VALUES (?, ?, ?) RETURNING discount_id, discount_code, discount_percent, expiry_date, active";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, code);
            statement.setBigDecimal(2, percent);
            statement.setObject(3, expiryDate);
            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return map(result);
            }
        }
    }

    java.util.Optional<Discount> update(long id, BigDecimal percent,
                                        java.time.LocalDate expiryDate, boolean active) throws SQLException {
        String sql = "UPDATE discounts SET discount_percent = ?, expiry_date = ?, active = ? "
                + "WHERE discount_id = ? RETURNING discount_id, discount_code, discount_percent, expiry_date, active";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(1, percent);
            statement.setObject(2, expiryDate);
            statement.setBoolean(3, active);
            statement.setLong(4, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? java.util.Optional.of(map(result)) : java.util.Optional.empty();
            }
        }
    }

    private Discount map(ResultSet result) throws SQLException {
        return new Discount(result.getLong(1), result.getString(2), result.getBigDecimal(3),
                result.getObject(4, java.time.LocalDate.class), result.getBoolean(5));
    }
}
