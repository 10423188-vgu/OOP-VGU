package app.modules.rental;

import app.shared.db.Database;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class RentalService {
    private final RentalRepository repository = new RentalRepository();

    public RentalOrder create(long customerId, LocalDate start, LocalDate end,
                              String discountCode, List<RentalSelection> selections) throws SQLException {
        if (customerId <= 0 || start == null || end == null || end.isBefore(start)
                || start.isBefore(LocalDate.now()) || selections == null || selections.isEmpty()) {
            throw new IllegalArgumentException("Invalid rental dates or items");
        }
        Set<Long> seen = new HashSet<>();
        for (RentalSelection item : selections) {
            if (item == null || item.clothingId() <= 0 || item.quantity() <= 0
                    || !seen.add(item.clothingId())) {
                throw new IllegalArgumentException("Items must have unique positive ids and quantities");
            }
        }
        List<Long> ids = new ArrayList<>(seen);
        ids.sort(Comparator.naturalOrder());

        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                if (!repository.isCustomer(connection, customerId)) {
                    throw new IllegalArgumentException("Customer does not exist");
                }
                // The stock row locks serialize overlapping reservations for the same clothing item.
                Map<Long, RentalRepository.Stock> stock = repository.lockStock(connection, ids);
                Map<Long, Integer> reserved = repository.reserved(connection, ids, start, end);
                BigDecimal subtotal = BigDecimal.ZERO;
                for (RentalSelection item : selections) {
                    RentalRepository.Stock value = stock.get(item.clothingId());
                    if (value == null || !value.active() || item.quantity() > value.quantity()
                            - reserved.getOrDefault(item.clothingId(), 0)) {
                        throw new IllegalStateException("Clothing is unavailable for the selected dates: "
                                + item.clothingId());
                    }
                    subtotal = subtotal.add(value.price().multiply(BigDecimal.valueOf(item.quantity())));
                }
                long days = ChronoUnit.DAYS.between(start, end) + 1;
                BigDecimal total = subtotal.multiply(BigDecimal.valueOf(days));
                Long discountId = null;
                if (discountCode != null && !discountCode.isBlank()) {
                    RentalRepository.DiscountValue discount = repository.activeDiscount(connection,
                            discountCode.strip().toUpperCase(Locale.ROOT)).orElseThrow(
                            () -> new IllegalArgumentException("Invalid or expired discount code"));
                    discountId = discount.id();
                    total = total.multiply(BigDecimal.ONE.subtract(
                            discount.percent().divide(new BigDecimal("100"))));
                }
                total = total.setScale(2, RoundingMode.HALF_UP);
                long orderId = repository.insertOrder(connection, customerId, start, end, discountId, total);
                repository.insertItems(connection, orderId, selections, stock);
                RentalOrder order = repository.find(connection, orderId).orElseThrow();
                connection.commit();
                return order;
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    public List<RentalOrder> list(long actorId, boolean admin) throws SQLException {
        return repository.list(admin ? null : actorId);
    }

    public Optional<Availability> availability(long clothingId, LocalDate start,
                                               LocalDate end) throws SQLException {
        if (clothingId <= 0 || start == null || end == null || end.isBefore(start)) {
            throw new IllegalArgumentException("Invalid clothing id or dates");
        }
        try (Connection connection = Database.getConnection()) {
            Optional<RentalRepository.Stock> stock = repository.stock(connection, clothingId);
            if (stock.isEmpty() || !stock.get().active()) return Optional.empty();
            int held = repository.reserved(connection, List.of(clothingId), start, end)
                    .getOrDefault(clothingId, 0);
            return Optional.of(new Availability(clothingId, stock.get().quantity(), held,
                    Math.max(0, stock.get().quantity() - held)));
        }
    }

    public Optional<RentalOrder> find(long orderId, long actorId, boolean admin) throws SQLException {
        return repository.find(orderId).filter(order -> admin || order.customerId() == actorId);
    }

    public Optional<RentalOrder> confirm(long orderId) throws SQLException {
        if (!repository.changeStatus(orderId, "PENDING", "CONFIRMED", null)) return Optional.empty();
        return repository.find(orderId);
    }

    public Optional<RentalOrder> cancel(long orderId, long actorId, boolean admin) throws SQLException {
        if (!repository.changeStatus(orderId, "PENDING", "CANCELLED", admin ? null : actorId)) {
            return Optional.empty();
        }
        return repository.find(orderId);
    }

    public void completeIfAllReturned(Connection connection, long orderId) throws SQLException {
        repository.completeIfAllReturned(connection, orderId);
    }
}
