package rental.model;

public class ClothingItem {
    private long id;
    private long categoryId;
    private String name;
    private String size;
    private String color;
    private double rentalPrice;
    private int stockQuantity;
    private boolean active;

    public ClothingItem() {
    }

    public ClothingItem(long id, long categoryId, String name, String size,
                        String color, double rentalPrice, int stockQuantity, boolean active) {
        this.id = id;
        this.categoryId = categoryId;
        this.name = name;
        this.size = size;
        this.color = color;
        this.rentalPrice = rentalPrice;
        this.stockQuantity = stockQuantity;
        this.active = active;
    }

    public long getId() { return id; }
    public void setId(long id) { this.id = id; }

    public long getCategoryId() { return categoryId; }
    public void setCategoryId(long categoryId) { this.categoryId = categoryId; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getSize() { return size; }
    public void setSize(String size) { this.size = size; }

    public String getColor() { return color; }
    public void setColor(String color) { this.color = color; }

    public double getRentalPrice() { return rentalPrice; }
    public void setRentalPrice(double rentalPrice) { this.rentalPrice = rentalPrice; }

    public int getStockQuantity() { return stockQuantity; }
    public void setStockQuantity(int stockQuantity) { this.stockQuantity = stockQuantity; }

    public boolean isActive() { return active; }
    public void setActive(boolean active) { this.active = active; }

    @Override
    public String toString() {
        return "#" + id + " - " + name + " (" + size + ", " + color + ")";
    }
}
