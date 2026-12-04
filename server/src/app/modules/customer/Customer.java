package app.modules.customer;

/** A rental customer's contact record, separate from staff login accounts. */
public record Customer(long id, String fullName, String phone, String email) {
}
