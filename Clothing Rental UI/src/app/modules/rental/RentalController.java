package app.modules.rental;

import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public final class RentalController {
    private final RentalService service = new RentalService();

    public RentalOrder create(long customerId, LocalDate start, LocalDate end,
                              String discountCode, List<RentalSelection> items) throws SQLException {
        return service.create(customerId, start, end, discountCode, items);
    }
    public List<RentalOrder> list(long actorId, boolean admin) throws SQLException {
        return service.list(actorId, admin);
    }
    public Optional<Availability> availability(long clothingId, LocalDate start,
                                               LocalDate end) throws SQLException {
        return service.availability(clothingId, start, end);
    }
    public Optional<RentalOrder> find(long orderId, long actorId, boolean admin) throws SQLException {
        return service.find(orderId, actorId, admin);
    }
    public Optional<RentalOrder> confirm(long orderId) throws SQLException { return service.confirm(orderId); }
    public Optional<RentalOrder> cancel(long orderId, long actorId, boolean admin) throws SQLException {
        return service.cancel(orderId, actorId, admin);
    }
}
