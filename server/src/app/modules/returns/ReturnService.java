package app.modules.returns;

import app.modules.rental.RentalService;
import app.shared.db.Database;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public final class ReturnService {
    private static final Set<String> CONDITIONS = Set.of("GOOD", "DAMAGED", "LOST");
    private final ReturnRepository repository = new ReturnRepository();
    private final RentalService rentalService = new RentalService();

    public List<ReturnRecord> list(long orderId) throws SQLException {
        if (orderId <= 0) throw new IllegalArgumentException("Invalid order id");
        return repository.list(orderId);
    }

    public ReturnRecord record(long itemId, LocalDate date, String condition,
                               BigDecimal lateFee, BigDecimal damageFee) throws SQLException {
        if (itemId <= 0 || date == null || date.isAfter(LocalDate.now())
                || condition == null || !CONDITIONS.contains(condition)
                || invalidFee(lateFee) || invalidFee(damageFee)) {
            throw new IllegalArgumentException("Invalid return record");
        }
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                ReturnRepository.OrderItem item = repository.lockOrderItem(connection, itemId)
                        .orElseThrow(() -> new IllegalArgumentException("Rental item does not exist"));
                if (!"CONFIRMED".equals(item.status()) || date.isBefore(item.rentalDate())) {
                    throw new IllegalStateException("Item cannot be returned in this state or date");
                }
                ReturnRecord record = repository.insert(connection, itemId, date,
                        condition, lateFee, damageFee);
                if (!"GOOD".equals(condition)) {
                    repository.removeUnavailableStock(connection, item.clothingId(), item.quantity());
                }
                rentalService.completeIfAllReturned(connection, item.orderId());
                connection.commit();
                return record;
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    private boolean invalidFee(BigDecimal value) {
        return value == null || value.signum() < 0 || value.scale() > 2 || value.precision() > 12;
    }
}
