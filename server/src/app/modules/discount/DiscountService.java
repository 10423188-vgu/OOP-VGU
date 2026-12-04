package app.modules.discount;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

public final class DiscountService {
    private final DiscountRepository repository = new DiscountRepository();

    public List<Discount> list() throws SQLException { return repository.list(); }

    public Discount create(String code, BigDecimal percent, LocalDate expiryDate) throws SQLException {
        if (code == null || code.isBlank() || code.strip().length() > 50 || percent == null
                || percent.signum() < 0 || percent.compareTo(new BigDecimal("100")) > 0
                || percent.scale() > 2 || expiryDate == null || expiryDate.isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Invalid discount");
        }
        return repository.create(code.strip().toUpperCase(Locale.ROOT), percent, expiryDate);
    }

    public Optional<Discount> update(long id, BigDecimal percent, LocalDate expiryDate,
                                     boolean active) throws SQLException {
        if (id <= 0 || percent == null || percent.signum() < 0
                || percent.compareTo(new BigDecimal("100")) > 0 || percent.scale() > 2
                || expiryDate == null || (active && expiryDate.isBefore(LocalDate.now()))) {
            throw new IllegalArgumentException("Invalid discount");
        }
        return repository.update(id, percent, expiryDate, active);
    }
}
