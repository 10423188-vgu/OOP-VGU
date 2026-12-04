package app.modules.returns;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;

public final class ReturnController {
    private final ReturnService service = new ReturnService();
    public List<ReturnRecord> list(long orderId) throws SQLException { return service.list(orderId); }
    public ReturnRecord record(long itemId, LocalDate date, String condition,
                               BigDecimal lateFee, BigDecimal damageFee) throws SQLException {
        return service.record(itemId, date, condition, lateFee, damageFee);
    }
}
