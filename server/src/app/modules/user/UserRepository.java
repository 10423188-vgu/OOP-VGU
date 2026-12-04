package app.modules.user;

import app.shared.db.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class UserRepository {
    private static final String COLUMNS =
            "user_id, full_name, email, phone, address, role, created_at";

    User create(String fullName, String email, String passwordHash,
                String phone, String address) throws SQLException {
        String sql = "INSERT INTO users (full_name, email, password_hash, phone, address, role) "
                + "VALUES (?, ?, ?, ?, ?, ?) RETURNING " + COLUMNS;
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement lock = connection.prepareStatement(
                        "SELECT pg_advisory_xact_lock(hashtext('rental.staff-registration'))")) {
                    lock.execute();
                }
                boolean first;
                try (PreparedStatement count = connection.prepareStatement(
                        "SELECT NOT EXISTS (SELECT 1 FROM users)");
                     ResultSet result = count.executeQuery()) {
                    result.next();
                    first = result.getBoolean(1);
                }
                User created;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, fullName);
                    statement.setString(2, email);
                    statement.setString(3, passwordHash);
                    statement.setString(4, phone);
                    statement.setString(5, address);
                    statement.setString(6, first ? "ADMIN" : "STAFF_PENDING");
                    try (ResultSet result = statement.executeQuery()) {
                        if (!result.next()) throw new SQLException("Creating a user returned no row");
                        created = mapUser(result);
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

    Optional<Credential> findCredentialByEmail(String email) throws SQLException {
        String sql = "SELECT " + COLUMNS + ", password_hash FROM users WHERE email = ?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, email);
            try (ResultSet result = statement.executeQuery()) {
                return result.next()
                        ? Optional.of(new Credential(mapUser(result), result.getString("password_hash")))
                        : Optional.empty();
            }
        }
    }

    List<User> listStaff() throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM users ORDER BY user_id";
        List<User> users = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) users.add(mapUser(result));
        }
        return users;
    }

    Optional<User> approveStaff(long id) throws SQLException {
        String sql = "UPDATE users SET role = 'STAFF' WHERE user_id = ? "
                + "AND role = 'STAFF_PENDING' RETURNING " + COLUMNS;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
            }
        }
    }

    Optional<Credential> findCredentialById(long id) throws SQLException {
        String sql = "SELECT " + COLUMNS + ", password_hash FROM users WHERE user_id = ?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next()
                        ? Optional.of(new Credential(mapUser(result), result.getString("password_hash")))
                        : Optional.empty();
            }
        }
    }

    Optional<User> findById(long id) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM users WHERE user_id = ?";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
            }
        }
    }

    Optional<User> updateProfile(long id, String fullName, String phone,
                                 String address) throws SQLException {
        String sql = "UPDATE users SET full_name = ?, phone = ?, address = ? "
                + "WHERE user_id = ? RETURNING " + COLUMNS;
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, fullName);
            statement.setString(2, phone);
            statement.setString(3, address);
            statement.setLong(4, id);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(mapUser(result)) : Optional.empty();
            }
        }
    }

    boolean changePassword(long id, String oldHash, String newHash) throws SQLException {
        String sql = "UPDATE users SET password_hash = ? WHERE user_id = ? AND password_hash = ?";
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                int updated;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, newHash);
                    statement.setLong(2, id);
                    statement.setString(3, oldHash);
                    updated = statement.executeUpdate();
                }
                if (updated == 1) new AuthRepository().revokeAll(connection, id);
                connection.commit();
                return updated == 1;
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    static User mapUser(ResultSet result) throws SQLException {
        return new User(result.getLong("user_id"), result.getString("full_name"),
                result.getString("email"), result.getString("phone"),
                result.getString("address"),
                User.Role.valueOf(result.getString("role")),
                result.getObject("created_at", java.time.OffsetDateTime.class));
    }

    record Credential(User user, String passwordHash) {
    }
}
