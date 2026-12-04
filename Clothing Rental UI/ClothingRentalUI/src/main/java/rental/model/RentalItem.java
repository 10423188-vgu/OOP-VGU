package rental.model;

public class RentalItem {
    private long id;
    private long clothingId;
    private int quantity;
    private double rentalPrice;

    public RentalItem() {
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getClothingId() { return clothingId; }
    public void setClothingId(long clothingId) { this.clothingId = clothingId; }

    public int getQuantity() { return quantity; }
    public void setQuantity(int quantity) { this.quantity = quantity; }

    public double getRentalPrice() { return rentalPrice; }
    public void setRentalPrice(double rentalPrice) { this.rentalPrice = rentalPrice; }
}
