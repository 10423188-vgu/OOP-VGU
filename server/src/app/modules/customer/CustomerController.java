package app.modules.customer;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Customer profiles managed by shop staff from the rental desk. */
public final class CustomerController {
    private final CustomerService service = new CustomerService();

    public void ensureSchema() throws SQLException { service.ensureSchema(); }
    public List<Customer> list() throws SQLException { return service.list(); }
    public Customer create(String fullName, String phone) throws SQLException {
        return service.create(fullName, phone);
    }
    public Optional<Customer> update(long id, String fullName, String phone) throws SQLException {
        return service.update(id, fullName, phone);
    }
    public boolean delete(long id) throws SQLException { return service.delete(id); }
}
