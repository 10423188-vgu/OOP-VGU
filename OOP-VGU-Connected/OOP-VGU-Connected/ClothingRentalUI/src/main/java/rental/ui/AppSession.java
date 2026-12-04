package rental.ui;

import rental.api.ApiClient;
import rental.api.Models;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

final class AppSession {
    final ApiClient api = new ApiClient();
    List<Models.Category> categories = List.of();
    List<Models.ClothingItem> catalog = List.of();
    final List<Models.DraftLine> draft = new ArrayList<>();
    List<Models.RentalOrder> orders = List.of();
    final Map<Long, String> categoryNames = new LinkedHashMap<>();

    void setCatalogData(List<Models.Category> cats, List<Models.ClothingItem> items) {
        this.categories = cats == null ? List.of() : List.copyOf(cats);
        this.catalog = items == null ? List.of() : List.copyOf(items);
        categoryNames.clear();
        for (Models.Category c : this.categories) {
            categoryNames.put(c.id(), c.name());
        }
    }

    String categoryName(long categoryId) {
        return categoryNames.getOrDefault(categoryId, "Category #" + categoryId);
    }

    String clothingName(long clothingId) {
        for (Models.ClothingItem item : catalog) {
            if (item.id() == clothingId) return item.name() + " (" + item.size() + ")";
        }
        return "Clothing #" + clothingId;
    }

    boolean isLoggedIn() { return api.currentUser() != null; }
    boolean isAdmin() { return api.currentUser() != null && api.currentUser().isAdmin(); }
    boolean isCustomer() { return api.currentUser() != null && api.currentUser().isCustomer(); }

    void addToDraft(Models.ClothingItem item) {
        if (item == null || !item.active() || item.stockQuantity() <= 0) {
            throw new IllegalArgumentException("Choose an available garment with stock > 0.");
        }
        for (int i = 0; i < draft.size(); i++) {
            Models.DraftLine line = draft.get(i);
            if (line.item().id() == item.id()) {
                int nextQty = line.quantity() + 1;
                if (nextQty > item.stockQuantity()) {
                    throw new IllegalArgumentException("Only " + item.stockQuantity() + " in stock for " + item.name() + ".");
                }
                draft.set(i, new Models.DraftLine(item, nextQty));
                return;
            }
        }
        draft.add(new Models.DraftLine(item, 1));
    }

    boolean inDraft(Models.ClothingItem item) {
        if (item == null) return false;
        return draft.stream().anyMatch(d -> d.item().id() == item.id());
    }

    BigDecimal dailySubtotal() {
        BigDecimal sum = BigDecimal.ZERO;
        for (Models.DraftLine line : draft) {
            sum = sum.add(line.dailySubtotal());
        }
        return sum;
    }

    Models.Quote quote(String pickupText, String dueText) {
        LocalDate pickup = parseDate(pickupText, "pickup date");
        LocalDate due = parseDate(dueText, "due date");
        if (pickup.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Pickup date cannot be in the past.");
        }
        if (due.isBefore(pickup)) {
            throw new IllegalArgumentException("Due date must be on or after pickup date.");
        }
        long days = ChronoUnit.DAYS.between(pickup, due) + 1;
        BigDecimal daily = dailySubtotal();
        return new Models.Quote(pickup, due, days, daily, daily.multiply(BigDecimal.valueOf(days)));
    }

    private static LocalDate parseDate(String raw, String label) {
        String input = raw == null ? "" : raw.strip();
        try {
            if (!input.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")) {
                throw new DateTimeParseException("format", input, 0);
            }
            return LocalDate.parse(input);
        } catch (DateTimeParseException ex) {
            throw new IllegalArgumentException("Enter a valid " + label + " in YYYY-MM-DD format.");
        }
    }

    static boolean matches(String query, String... fields) {
        if (query == null || query.isBlank()) return true;
        return searchKey(String.join(" ", fields)).contains(searchKey(query));
    }

    private static String searchKey(String value) {
        String lower = value.strip().toLowerCase(Locale.ROOT).replace('đ', 'd');
        return Normalizer.normalize(lower, Normalizer.Form.NFD).replaceAll("\\p{M}+", "");
    }
}
