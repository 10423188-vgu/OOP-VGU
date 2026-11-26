package rental.ui;

import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Screen data for one open rental desk. A new window starts with the sample catalog. */
final class DemoSession {
    record Garment(String id, String name, String category, String size, int dailyRate) {
        @Override public String toString() { return id + " · " + name + " (" + size + ")"; }
    }

    record Customer(String id, String name, String phone) {
        @Override public String toString() { return id + " · " + name; }
    }

    record Quote(LocalDate pickup, LocalDate due, long days, long dailyRate, long total) {}

    static final class Ticket {
        final String id;
        final Customer customer;
        final List<Garment> garments;
        final Quote quote;
        private LocalDate returnedOn;

        Ticket(String id, Customer customer, List<Garment> garments, Quote quote) {
            this.id = id;
            this.customer = customer;
            this.garments = List.copyOf(garments);
            this.quote = quote;
        }

        boolean isOpen() { return returnedOn == null; }
        String status() { return isOpen() ? "Open" : "Returned"; }
        LocalDate returnedOn() { return returnedOn; }
    }

    final List<Garment> catalog = List.of(
            new Garment("C101", "Olive linen jacket", "Outerwear", "M", 120_000),
            new Garment("C102", "Silk slip dress", "Dress", "S", 180_000),
            new Garment("C103", "Charcoal two-piece suit", "Suit", "L", 250_000),
            new Garment("C104", "Ivory áo dài", "Áo dài", "M", 220_000),
            new Garment("C105", "Pleated midi skirt", "Skirt", "S", 90_000),
            new Garment("C106", "Navy dinner jacket", "Outerwear", "L", 160_000));
    final List<Customer> customers = new ArrayList<>(List.of(
            new Customer("CU001", "Mai Nguyen", "0900000001"),
            new Customer("CU002", "An Le", "0900000002")));
    final List<Garment> draft = new ArrayList<>();
    final List<Ticket> tickets = new ArrayList<>();
    Customer draftCustomer;

    static boolean matches(String query, String... fields) {
        return searchKey(String.join(" ", fields)).contains(searchKey(query));
    }

    private static String searchKey(String value) {
        String lower = value.strip().toLowerCase(Locale.ROOT).replace('đ', 'd');
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
    }

    boolean isAvailable(Garment garment) {
        for (Ticket ticket : tickets) {
            if (ticket.isOpen() && ticket.garments.contains(garment)) return false;
        }
        return true;
    }

    Customer register(String fullName, String phone) {
        String name = fullName.strip();
        if (name.isEmpty() || name.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException("Enter the customer's full name on one line.");
        }
        String number = phone.strip().replaceAll("[ .()\\-]", "");
        if (number.startsWith("+84")) number = "0" + number.substring(3);
        if (!number.matches("0[0-9]{9}")) {
            throw new IllegalArgumentException("Enter a 10-digit number starting with 0, or use +84.");
        }
        for (Customer existing : customers) {
            if (existing.phone().equals(number)) {
                throw new IllegalArgumentException("Phone already registered to " + existing.id() + ".");
            }
        }
        String id = String.format(Locale.ROOT, "CU%03d", customers.size() + 1);
        Customer customer = new Customer(id, name, number);
        customers.add(customer);
        return customer;
    }

    void addToDraft(Garment garment) {
        if (garment == null || !catalog.contains(garment) || !isAvailable(garment)) {
            throw new IllegalArgumentException("Choose an available garment.");
        }
        if (draft.contains(garment)) throw new IllegalArgumentException("This garment is already in the draft.");
        draft.add(garment);
    }

    long dailySubtotal() {
        return draft.stream().mapToLong(Garment::dailyRate).sum();
    }

    Quote quote(String dueText) {
        String input = dueText.strip();
        LocalDate due;
        try {
            if (!input.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                throw new DateTimeParseException("format", input, 0);
            }
            due = LocalDate.parse(input);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Enter a valid due date in YYYY-MM-DD format.");
        }
        LocalDate today = LocalDate.now();
        if (due.isBefore(today)) throw new IllegalArgumentException("Due date must be on or after pickup.");
        long days = ChronoUnit.DAYS.between(today, due) + 1;
        long daily = dailySubtotal();
        return new Quote(today, due, days, daily, days * daily);
    }

    Ticket confirm(String dueText, Quote displayedQuote) {
        if (draftCustomer == null) throw new IllegalArgumentException("Choose a customer.");
        if (draft.isEmpty()) throw new IllegalArgumentException("Add a garment to the draft.");
        for (Garment garment : draft) {
            if (!isAvailable(garment)) throw new IllegalArgumentException(garment.id() + " is already rented.");
        }
        Quote quote = quote(dueText);
        if (!quote.equals(displayedQuote)) {
            throw new IllegalArgumentException("The estimate changed. Review the updated total before confirming.");
        }
        String id = String.format(Locale.ROOT, "R%03d", tickets.size() + 1);
        Ticket ticket = new Ticket(id, draftCustomer, draft, quote);
        tickets.add(0, ticket);
        draft.clear();
        draftCustomer = null;
        return ticket;
    }

    void markReturned(Ticket ticket) {
        if (ticket == null || !tickets.contains(ticket) || !ticket.isOpen()) {
            throw new IllegalArgumentException("Choose an open rental.");
        }
        ticket.returnedOn = LocalDate.now();
    }
}
