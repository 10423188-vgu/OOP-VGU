package rental.model;

public class ReturnRecord {
    private long id;
    private long rentalItemId;
    private String actualReturnDate;
    private String condition;
    private double lateFee;
    private double damageFee;

    public ReturnRecord() {
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getRentalItemId() { return rentalItemId; }
    public void setRentalItemId(long rentalItemId) { this.rentalItemId = rentalItemId; }

    public String getActualReturnDate() { return actualReturnDate; }
    public void setActualReturnDate(String actualReturnDate) { this.actualReturnDate = actualReturnDate; }

    public String getCondition() { return condition; }
    public void setCondition(String condition) { this.condition = condition; }

    public double getLateFee() { return lateFee; }
    public void setLateFee(double lateFee) { this.lateFee = lateFee; }

    public double getDamageFee() { return damageFee; }
    public void setDamageFee(double damageFee) { this.damageFee = damageFee; }
}
