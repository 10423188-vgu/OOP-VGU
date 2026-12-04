package rental.api;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public final class Models {
    private Models() { }

    public record Category(long id, String name, String description) {
        @Override public String toString() { return name; }
    }

    public record ClothingItem(long id, long categoryId, String name, String size,
                               String color, BigDecimal rentalPrice, int stockQuantity,
                               boolean active) {
        @Override public String toString() {
            return "#" + id + " · " + name + " (" + size + ", " + color + ")";
        }
    }

    public record Availability(long clothingId, int stockQuantity, int reservedQuantity,
                               int availableQuantity) { }

    public record User(long id, String fullName, String email, String phone,
                       String address, String role, String createdAt) {
        public boolean isAdmin() { return "ADMIN".equalsIgnoreCase(role); }
        public boolean isCustomer() { return "CUSTOMER".equalsIgnoreCase(role); }
        @Override public String toString() { return fullName + " (" + email + ")"; }
    }

    public record AuthTokens(User user, String accessToken, String refreshToken, String tokenType,
                             String accessExpiresAt, String refreshExpiresAt) { }

    public record RentalItem(long id, long clothingId, int quantity, BigDecimal rentalPrice) { }

    public record RentalOrder(long id, long customerId, LocalDate rentalDate,
                              LocalDate expectedReturnDate, Long discountId,
                              BigDecimal totalPrice, BigDecimal depositAmount,
                              String status, List<RentalItem> items) { }

    public record Payment(long id, long orderId, BigDecimal amount, String paymentDate,
                          String method, String type, String status) { }

    public record ReturnRecord(long id, long rentalItemId, LocalDate actualReturnDate,
                               String condition, BigDecimal lateFee, BigDecimal damageFee) { }

    public record DraftLine(ClothingItem item, int quantity) {
        public BigDecimal dailySubtotal() {
            return item.rentalPrice().multiply(BigDecimal.valueOf(quantity));
        }
    }

    public record Quote(LocalDate pickup, LocalDate due, long days,
                        BigDecimal dailySubtotal, BigDecimal total) { }

    public record ErrorBody(String error) { }
}
