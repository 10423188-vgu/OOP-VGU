package rental.model;

import java.util.ArrayList;

public class RentalOrder {
    private long id;
    private long customerId;
    private String rentalDate;
    private String expectedReturnDate;
    private double totalPrice;
    private String status;
    private ArrayList<RentalItem> items;

    public RentalOrder() {
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getCustomerId() { return customerId; }
    public void setCustomerId(long customerId) { this.customerId = customerId; }

    public String getRentalDate() { return rentalDate; }
    public void setRentalDate(String rentalDate) { this.rentalDate = rentalDate; }

    public String getExpectedReturnDate() { return expectedReturnDate; }
    public void setExpectedReturnDate(String expectedReturnDate) { this.expectedReturnDate = expectedReturnDate; }

    public double getTotalPrice() { return totalPrice; }
    public void setTotalPrice(double totalPrice) { this.totalPrice = totalPrice; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public ArrayList<RentalItem> getItems() { return items; }
    public void setItems(ArrayList<RentalItem> items) { this.items = items; }
}
