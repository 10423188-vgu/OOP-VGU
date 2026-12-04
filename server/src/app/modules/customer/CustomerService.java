package app.modules.customer;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

final class CustomerService {
    private final CustomerRepository repository = new CustomerRepository();

    void ensureSchema() throws SQLException { repository.ensureSchema(); }

    List<Customer> list() throws SQLException { return repository.list(); }

    Customer create(String fullName, String phone) throws SQLException {
        return repository.create(validName(fullName), normalizePhone(phone));
    }

    Optional<Customer> update(long id, String fullName, String phone) throws SQLException {
        requireId(id);
        return repository.update(id, validName(fullName), normalizePhone(phone));
    }

    /** Returns false when no such customer exists. */
    boolean delete(long id) throws SQLException {
        requireId(id);
        return switch (repository.delete(id)) {
            case DELETED -> true;
            case NOT_FOUND -> false;
            case HAS_ORDERS -> throw new IllegalStateException(
                    "This customer has rental orders and cannot be deleted");
        };
    }

    private static void requireId(long id) {
        if (id <= 0) throw new IllegalArgumentException("Invalid customer id");
    }

    private static String validName(String value) {
        String name = value == null ? "" : value.strip();
        if (name.isEmpty() || name.length() > 150 || name.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Enter the customer's full name on one line (up to 150 characters)");
        }
        return name;
    }

    /** Stores Vietnamese numbers as 10 digits starting with 0, so +84 and 0 forms match. */
    static String normalizePhone(String value) {
        String number = value == null ? "" : value.strip().replaceAll("[ .()\\-]", "");
        if (number.startsWith("+84")) number = "0" + number.substring(3);
        if (!number.matches("0[0-9]{9}")) {
            throw new IllegalArgumentException("Enter a 10-digit phone number starting with 0, or use +84");
        }
        return number;
    }
}
