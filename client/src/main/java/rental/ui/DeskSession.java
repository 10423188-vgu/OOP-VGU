package rental.ui;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Desk data loaded from the backend API. Only the rental draft lives in this window;
 * customers, garments and rentals are stored in PostgreSQL through the API.
 */
final class DeskSession {
    static final String PENDING = "Pending";
    static final String OPEN = "Open";
    static final String RETURNED = "Returned";
    static final String CANCELLED = "Cancelled";

    record Garment(String id, long key, String name, String category, String size, long dailyRate,
                   int available) {
        @Override public String toString() { return id + " · " + name + " (" + size + ")"; }
    }

    record Customer(String id, long key, String name, String phone) {
        @Override public String toString() { return id + " · " + name; }
    }

    record StaffAccount(long id, String name, String email, String role) { }
    record Category(long id, String name) {
        @Override public String toString() { return name; }
    }
    record InventoryItem(long id, long categoryId, String name, String size, String color,
                         long price, int stock, boolean active) { }
    record Discount(long id, String code, BigDecimal percent, LocalDate expiry, boolean active) { }
    record PaymentSummary(long rentalPaid, long depositPaid, long depositRefunded,
                          long feesPaid, long feesDue) { }

    record Quote(LocalDate pickup, LocalDate due, long days, long dailyRate, long total) {}

    static final class Ticket {
        final String id;
        final long key;
        final Customer customer;
        final List<Garment> garments;
        final List<Long> itemKeys;
        final List<Integer> itemQuantities;
        final Quote quote;
        private final String status;
        private LocalDate returnedOn;

        Ticket(String id, long key, Customer customer, List<Garment> garments, List<Long> itemKeys,
               List<Integer> itemQuantities,
               Quote quote, String status) {
            this.id = id;
            this.key = key;
            this.customer = customer;
            this.garments = List.copyOf(garments);
            this.itemKeys = List.copyOf(itemKeys);
            this.itemQuantities = List.copyOf(itemQuantities);
            this.quote = quote;
            this.status = status;
        }

        boolean isOpen() { return OPEN.equals(status); }
        boolean isPending() { return PENDING.equals(status); }
        String status() { return status; }
    }

    private final ApiClient api;
    private Map<Long, Garment> garmentsByKey = Map.of();
    List<Garment> catalog = List.of();
    List<Customer> customers = List.of();
    List<Discount> discounts = List.of();
    List<Ticket> tickets = List.of();
    final List<Garment> draft = new ArrayList<>();
    final Map<Long, Integer> draftQuantities = new HashMap<>();
    Customer draftCustomer;

    DeskSession(ApiClient api) {
        this.api = api;
    }

    // ---- Loading -------------------------------------------------------------------------

    /** Fetches garments, customers and rentals again so every screen shows saved data. */
    void reload() {
        Map<Long, String> categoryNames = new HashMap<>();
        for (Object row : Json.array(api.get("/api/categories"))) {
            Map<String, Object> category = Json.object(row);
            categoryNames.put(Json.longValue(category, "id"), Json.string(category, "name"));
        }
        String today = LocalDate.now().toString();
        List<Garment> active = new ArrayList<>();
        Map<Long, Garment> all = new HashMap<>();
        for (Object row : Json.array(api.get("/api/clothing?includeInactive=true"))) {
            Map<String, Object> item = Json.object(row);
            long key = Json.longValue(item, "id");
            boolean isActive = Boolean.TRUE.equals(item.get("active"));
            int available = 0;
            if (isActive) {
                Map<String, Object> free = Json.object(api.get("/api/clothing/" + key
                        + "/availability?start=" + today + "&end=" + today));
                available = Json.number(free, "availableQuantity").intValue();
            }
            Garment garment = new Garment(garmentId(key), key, Json.string(item, "name"),
                    categoryNames.getOrDefault(Json.longValue(item, "categoryId"), "—"),
                    Json.string(item, "size"), vnd(Json.number(item, "rentalPrice")), available);
            all.put(key, garment);
            if (isActive) active.add(garment);
        }
        garmentsByKey = all;
        catalog = List.copyOf(active);
        discounts = listDiscounts();
        reloadCustomers();
        reloadTickets();
        draft.replaceAll(old -> all.getOrDefault(old.key(), old));
        draft.removeIf(g -> catalog.stream().noneMatch(c -> c.key() == g.key()));
        draftQuantities.keySet().retainAll(draft.stream().map(Garment::key).toList());
    }

    private void reloadCustomers() {
        List<Customer> loaded = new ArrayList<>();
        for (Object row : Json.array(api.get("/api/customers"))) loaded.add(toCustomer(row));
        customers = List.copyOf(loaded);
        if (draftCustomer != null) draftCustomer = findCustomer(draftCustomer.key());
    }

    private void reloadTickets() {
        List<Ticket> loaded = new ArrayList<>();
        for (Object row : Json.array(api.get("/api/orders"))) {
            Map<String, Object> order = Json.object(row);
            long key = Json.longValue(order, "id");
            long customerKey = Json.longValue(order, "customerId");
            Customer customer = findCustomer(customerKey);
            if (customer == null) customer = new Customer(customerId(customerKey), customerKey, "Customer #" + customerKey, "");
            List<Garment> garments = new ArrayList<>();
            List<Long> itemKeys = new ArrayList<>();
            List<Integer> itemQuantities = new ArrayList<>();
            long daily = 0;
            for (Object itemRow : Json.array(order.get("items"))) {
                Map<String, Object> item = Json.object(itemRow);
                long clothingKey = Json.longValue(item, "clothingId");
                long price = vnd(Json.number(item, "rentalPrice"));
                Garment base = garmentsByKey.get(clothingKey);
                garments.add(base == null
                        ? new Garment(garmentId(clothingKey), clothingKey, "Item #" + clothingKey, "—", "—", price, 0)
                        : new Garment(base.id(), base.key(), base.name(), base.category(), base.size(), price, 0));
                itemKeys.add(Json.longValue(item, "id"));
                int quantity = Json.number(item, "quantity").intValue();
                itemQuantities.add(quantity);
                daily += price * quantity;
            }
            LocalDate pickup = LocalDate.parse(Json.string(order, "rentalDate"));
            LocalDate due = LocalDate.parse(Json.string(order, "expectedReturnDate"));
            Quote quote = new Quote(pickup, due, ChronoUnit.DAYS.between(pickup, due) + 1, daily,
                    vnd(Json.number(order, "totalPrice")));
            loaded.add(new Ticket(rentalId(key), key, customer, garments, itemKeys, itemQuantities, quote,
                    statusLabel(Json.string(order, "status"))));
        }
        tickets = List.copyOf(loaded);
    }

    List<StaffAccount> listStaff() {
        List<StaffAccount> accounts = new ArrayList<>();
        for (Object row : Json.array(api.get("/api/users/staff"))) {
            Map<String, Object> item = Json.object(row);
            accounts.add(new StaffAccount(Json.longValue(item, "id"),
                    Json.string(item, "fullName"), Json.string(item, "email"),
                    Json.string(item, "role")));
        }
        return accounts;
    }

    List<Category> listCategories() {
        List<Category> values = new ArrayList<>();
        for (Object row : Json.array(api.get("/api/categories"))) {
            Map<String, Object> item = Json.object(row);
            values.add(new Category(Json.longValue(item, "id"), Json.string(item, "name")));
        }
        return values;
    }

    List<InventoryItem> listInventory() {
        List<InventoryItem> values = new ArrayList<>();
        for (Object row : Json.array(api.get("/api/clothing?includeInactive=true"))) {
            Map<String, Object> item = Json.object(row);
            values.add(new InventoryItem(Json.longValue(item, "id"),
                    Json.longValue(item, "categoryId"), Json.string(item, "name"),
                    Json.string(item, "size"), Json.string(item, "color"),
                    vnd(Json.number(item, "rentalPrice")),
                    Json.number(item, "stockQuantity").intValue(),
                    Boolean.TRUE.equals(item.get("active"))));
        }
        return values;
    }

    List<Discount> listDiscounts() {
        List<Discount> values = new ArrayList<>();
        for (Object row : Json.array(api.get("/api/discounts"))) {
            Map<String, Object> item = Json.object(row);
            values.add(new Discount(Json.longValue(item, "id"), Json.string(item, "code"),
                    Json.number(item, "percent"), LocalDate.parse(Json.string(item, "expiryDate")),
                    Boolean.TRUE.equals(item.get("active"))));
        }
        return values;
    }

    void saveDiscount(Discount existing, String code, BigDecimal percent,
                      LocalDate expiry, boolean active) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("percent", percent);
        body.put("expiryDate", expiry.toString());
        if (existing == null) {
            body.put("code", code);
            api.post("/api/discounts", body);
        } else {
            body.put("active", active);
            api.put("/api/discounts/" + existing.id(), body);
        }
        discounts = listDiscounts();
    }

    void createCategory(String name) {
        api.post("/api/categories", Map.of("name", name));
    }

    void saveInventory(InventoryItem existing, Category category, String name, String size,
                       String color, long price, int stock, boolean active) {
        if (category == null) throw new IllegalArgumentException("Create or choose a category.");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("categoryId", category.id());
        body.put("name", name);
        body.put("size", size);
        body.put("color", color);
        body.put("rentalPrice", price);
        body.put("stockQuantity", stock);
        if (existing == null) api.post("/api/clothing", body);
        else {
            body.put("active", active);
            api.put("/api/clothing/" + existing.id(), body);
        }
    }

    void approveStaff(long id) {
        api.post("/api/users/staff/" + id + "/approve", Map.of());
    }

    // ---- Customers -----------------------------------------------------------------------

    Customer registerCustomer(String fullName, String phone) {
        Customer created = toCustomer(api.post("/api/customers", customerBody(fullName, phone)));
        reloadCustomers();
        return created;
    }

    Customer updateCustomer(Customer customer, String fullName, String phone) {
        if (customer == null) throw new IllegalArgumentException("Choose a customer to edit.");
        Customer updated = toCustomer(api.put("/api/customers/" + customer.key(), customerBody(fullName, phone)));
        reloadCustomers();
        reloadTickets();
        return updated;
    }

    void deleteCustomer(Customer customer) {
        if (customer == null) throw new IllegalArgumentException("Choose a customer to delete.");
        api.delete("/api/customers/" + customer.key());
        reloadCustomers();
    }

    Customer findCustomer(long key) {
        for (Customer customer : customers) if (customer.key() == key) return customer;
        return null;
    }

    private static Map<String, Object> customerBody(String fullName, String phone) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", fullName == null ? "" : fullName);
        body.put("phone", phone == null ? "" : phone);
        return body;
    }

    private static Customer toCustomer(Object row) {
        Map<String, Object> data = Json.object(row);
        long key = Json.longValue(data, "id");
        String phone = Json.string(data, "phone");
        return new Customer(customerId(key), key, Json.string(data, "fullName"), phone == null ? "" : phone);
    }

    // ---- Draft and checkout ---------------------------------------------------------------

    static boolean matches(String query, String... fields) {
        return searchKey(String.join(" ", fields)).contains(searchKey(query));
    }

    private static String searchKey(String value) {
        String lower = value.strip().toLowerCase(Locale.ROOT).replace('đ', 'd');
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
    }

    boolean isAvailable(Garment garment) {
        return garment != null && garment.available() > 0;
    }

    int availableFor(Garment garment, LocalDate due) {
        Map<String, Object> result = Json.object(api.get("/api/clothing/" + garment.key()
                + "/availability?start=" + LocalDate.now() + "&end=" + due));
        return Json.number(result, "availableQuantity").intValue();
    }

    boolean inDraft(Garment garment) {
        return garment != null && draft.stream().anyMatch(g -> g.key() == garment.key());
    }

    void addToDraft(Garment garment, int quantity) {
        if (garment == null || !isAvailable(garment)) {
            throw new IllegalArgumentException("Choose an available garment.");
        }
        if (quantity < 1 || quantity > garment.available()) {
            throw new IllegalArgumentException("Quantity exceeds available stock.");
        }
        if (inDraft(garment)) throw new IllegalArgumentException("This garment is already in the draft.");
        draft.add(garment);
        draftQuantities.put(garment.key(), quantity);
    }

    void addToDraft(Garment garment) { addToDraft(garment, 1); }

    void removeFromDraft(int row) {
        Garment garment = draft.remove(row);
        draftQuantities.remove(garment.key());
    }

    long dailySubtotal() {
        return draft.stream().mapToLong(g -> g.dailyRate() * draftQuantities.getOrDefault(g.key(), 1)).sum();
    }

    Quote quote(String dueText, String discountCode) {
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
        long total = days * daily;
        if (discountCode != null && !discountCode.isBlank()) {
            String code = discountCode.strip().toUpperCase(Locale.ROOT);
            Discount discount = discounts.stream().filter(d -> d.code().equals(code)
                    && d.active() && !d.expiry().isBefore(today)).findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Invalid or expired discount code."));
            total = BigDecimal.valueOf(total).multiply(BigDecimal.ONE.subtract(
                    discount.percent().divide(BigDecimal.valueOf(100))))
                    .setScale(0, RoundingMode.HALF_UP).longValueExact();
        }
        return new Quote(today, due, days, daily, total);
    }

    /** Saves the draft as a rental order, confirms it and returns its rental ID. */
    String confirm(String dueText, String discountCode, Quote displayedQuote) {
        if (draftCustomer == null) throw new IllegalArgumentException("Choose a customer.");
        if (draft.isEmpty()) throw new IllegalArgumentException("Add a garment to the draft.");
        for (Garment garment : draft) {
            if (!isAvailable(garment)) throw new IllegalArgumentException(garment.id() + " is already rented.");
        }
        Quote quote = quote(dueText, discountCode);
        if (!quote.equals(displayedQuote)) {
            throw new IllegalArgumentException("The estimate changed. Review the updated total before confirming.");
        }
        for (Garment garment : draft) {
            if (draftQuantities.getOrDefault(garment.key(), 1) > availableFor(garment, quote.due())) {
                throw new IllegalStateException(garment.id() + " does not have enough stock for the selected dates.");
            }
        }
        List<Map<String, Object>> items = new ArrayList<>();
        for (Garment garment : draft) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("clothingId", garment.key());
            item.put("quantity", draftQuantities.getOrDefault(garment.key(), 1));
            items.add(item);
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("customerId", draftCustomer.key());
        body.put("rentalDate", quote.pickup().toString());
        body.put("expectedReturnDate", quote.due().toString());
        body.put("items", items);
        if (discountCode != null && !discountCode.isBlank()) body.put("discountCode", discountCode.strip());
        long key = Json.longValue(Json.object(api.post("/api/orders", body)), "id");
        draft.clear();
        draftQuantities.clear();
        draftCustomer = null;
        try {
            api.post("/api/orders/" + key + "/confirm", Map.of());
        } catch (ApiClient.ApiException error) {
            reload();
            throw new ApiClient.ApiException(error.status, rentalId(key)
                    + " was saved as pending, but confirming failed: " + error.getMessage());
        }
        reload();
        return rentalId(key);
    }

    // ---- Ledger --------------------------------------------------------------------------

    void confirmPending(Ticket ticket) {
        if (ticket == null || !ticket.isPending()) throw new IllegalArgumentException("Choose a pending rental.");
        api.post("/api/orders/" + ticket.key + "/confirm", Map.of());
        reload();
    }

    void cancelPending(Ticket ticket) {
        if (ticket == null || !ticket.isPending()) throw new IllegalArgumentException("Choose a pending rental.");
        api.post("/api/orders/" + ticket.key + "/cancel", Map.of());
        reload();
    }

    Set<Long> returnedItems(Ticket ticket) {
        Set<Long> done = new HashSet<>();
        for (Object row : Json.array(api.get("/api/orders/" + ticket.key + "/returns"))) {
            done.add(Json.longValue(Json.object(row), "rentalItemId"));
        }
        return done;
    }

    void recordReturn(Ticket ticket, long itemKey, String condition, long lateFee, long damageFee) {
        if (ticket == null || !ticket.isOpen()) {
            throw new IllegalArgumentException("Choose an open rental.");
        }
        if (!ticket.itemKeys.contains(itemKey)) throw new IllegalArgumentException("Choose an item on this rental.");
        if (lateFee < 0 || damageFee < 0) throw new IllegalArgumentException("Fees cannot be negative.");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("rentalItemId", itemKey);
        body.put("actualReturnDate", LocalDate.now().toString());
        body.put("condition", condition);
        body.put("lateFee", lateFee);
        body.put("damageFee", damageFee);
        api.post("/api/returns", body);
        reload();
    }

    PaymentSummary paymentSummary(Ticket ticket) {
        long rentalPaid = 0, depositPaid = 0, depositRefunded = 0, feesPaid = 0, feesDue = 0;
        for (Object row : Json.array(api.get("/api/orders/" + ticket.key + "/payments"))) {
            Map<String, Object> payment = Json.object(row);
            long amount = vnd(Json.number(payment, "amount"));
            if (!"PAID".equals(Json.string(payment, "status"))) continue;
            switch (Json.string(payment, "type")) {
                case "RENTAL" -> rentalPaid += amount;
                case "DEPOSIT" -> depositPaid += amount;
                case "DEPOSIT_REFUND" -> depositRefunded += amount;
                case "FEE" -> feesPaid += amount;
            }
        }
        for (Object row : Json.array(api.get("/api/orders/" + ticket.key + "/returns"))) {
            Map<String, Object> record = Json.object(row);
            feesDue += vnd(Json.number(record, "lateFee")) + vnd(Json.number(record, "damageFee"));
        }
        return new PaymentSummary(rentalPaid, depositPaid, depositRefunded, feesPaid, feesDue);
    }

    void recordPayment(Ticket ticket, String type, String method, long amount) {
        if (ticket == null || ticket.isPending() || CANCELLED.equals(ticket.status())) {
            throw new IllegalArgumentException("Choose a confirmed rental.");
        }
        if (amount <= 0) throw new IllegalArgumentException("Enter an amount greater than zero.");
        api.post("/api/payments", Map.of("orderId", ticket.key, "type", type,
                "method", method, "amount", amount));
    }

    /** The latest return date on a returned rental, loaded the first time it is shown. */
    LocalDate returnedOn(Ticket ticket) {
        if (ticket == null || !RETURNED.equals(ticket.status())) return null;
        if (ticket.returnedOn == null) {
            for (Object row : Json.array(api.get("/api/orders/" + ticket.key + "/returns"))) {
                LocalDate date = LocalDate.parse(Json.string(Json.object(row), "actualReturnDate"));
                if (ticket.returnedOn == null || date.isAfter(ticket.returnedOn)) ticket.returnedOn = date;
            }
        }
        return ticket.returnedOn;
    }

    // ---- Formatting ----------------------------------------------------------------------

    private static String statusLabel(String status) {
        return switch (status == null ? "" : status) {
            case "PENDING" -> PENDING;
            case "CONFIRMED" -> OPEN;
            case "COMPLETED" -> RETURNED;
            case "CANCELLED" -> CANCELLED;
            default -> String.valueOf(status);
        };
    }

    private static long vnd(BigDecimal amount) {
        return amount.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }

    static String garmentId(long key) { return String.format(Locale.ROOT, "C%03d", key); }
    static String customerId(long key) { return String.format(Locale.ROOT, "CU%03d", key); }
    static String rentalId(long key) { return String.format(Locale.ROOT, "R%03d", key); }
}
