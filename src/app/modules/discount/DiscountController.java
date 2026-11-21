package app.modules.discount;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public final class DiscountController {
    private final DiscountService service = new DiscountService();
    public List<Discount> list() throws SQLException { return service.list(); }
    public Discount create(String code, BigDecimal percent, LocalDate expiryDate) throws SQLException {
        return service.create(code, percent, expiryDate);
    }
    public Optional<Discount> update(long id, BigDecimal percent, LocalDate expiryDate,
                                     boolean active) throws SQLException {
        return service.update(id, percent, expiryDate, active);
    }
}
