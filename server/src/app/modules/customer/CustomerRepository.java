package app.modules.customer;

import app.shared.db.Database;
import app.shared.db.StaffCustomerMigration;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

final class CustomerRepository {
    enum DeleteResult { DELETED, NOT_FOUND, HAS_ORDERS }

    private static final String COLUMNS = "customer_id, full_name, phone, email";

    void ensureSchema() throws SQLException { StaffCustomerMigration.run(); }

    List<Customer> list() throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM customers ORDER BY customer_id";
        List<Customer> customers = new ArrayList<>();
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {
            while (result.next()) customers.add(map(result));
        }
        return customers;
    }

    Customer create(String fullName, String phone) throws SQLException {
        String sql = "INSERT INTO customers (full_name, phone) VALUES (?, ?) "
                + "RETURNING " + COLUMNS;
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                lockPhones(connection);
                requireUnusedPhone(connection, phone, 0);
                Customer created;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, fullName);
                    statement.setString(2, phone);
                    try (ResultSet result = statement.executeQuery()) {
                        result.next();
                        created = map(result);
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

    Optional<Customer> update(long id, String fullName, String phone) throws SQLException {
        String sql = "UPDATE customers SET full_name = ?, phone = ? WHERE customer_id = ? "
                + "RETURNING " + COLUMNS;
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                lockPhones(connection);
                requireUnusedPhone(connection, phone, id);
                Optional<Customer> updated;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, fullName);
                    statement.setString(2, phone);
                    statement.setLong(3, id);
                    try (ResultSet result = statement.executeQuery()) {
                        updated = result.next() ? Optional.of(map(result)) : Optional.empty();
                    }
                }
                connection.commit();
                return updated;
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    DeleteResult delete(long id) throws SQLException {
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                DeleteResult outcome;
                if (!lockCustomer(connection, id)) {
                    outcome = DeleteResult.NOT_FOUND;
                } else if (hasOrders(connection, id)) {
                    outcome = DeleteResult.HAS_ORDERS;
                } else {
                    try (PreparedStatement statement = connection.prepareStatement(
                            "DELETE FROM customers WHERE customer_id = ?")) {
                        statement.setLong(1, id);
                        statement.executeUpdate();
                    }
                    outcome = DeleteResult.DELETED;
                }
                connection.commit();
                return outcome;
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    /** Serializes phone checks so two desks cannot save the same number at once. */
    private void lockPhones(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT pg_advisory_xact_lock(hashtext('customers.phone'))")) {
            statement.execute();
        }
    }

    private void requireUnusedPhone(Connection connection, String phone, long exceptId)
            throws SQLException {
        String sql = "SELECT 1 FROM customers WHERE phone = ? AND customer_id <> ?";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, phone);
            statement.setLong(2, exceptId);
            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    throw new IllegalStateException("This phone number is already registered");
                }
            }
        }
    }

    private boolean lockCustomer(Connection connection, long id) throws SQLException {
        String sql = "SELECT 1 FROM customers WHERE customer_id = ? FOR UPDATE";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) { return result.next(); }
        }
    }

    private boolean hasOrders(Connection connection, long id) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                "SELECT 1 FROM rental_orders WHERE customer_id = ? LIMIT 1")) {
            statement.setLong(1, id);
            try (ResultSet result = statement.executeQuery()) { return result.next(); }
        }
    }

    private static Customer map(ResultSet result) throws SQLException {
        return new Customer(result.getLong("customer_id"), result.getString("full_name"),
                result.getString("phone"), result.getString("email"));
    }
}
