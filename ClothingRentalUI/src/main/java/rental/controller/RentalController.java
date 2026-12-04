package rental.controller;

import rental.model.CartItem;
import rental.model.Category;
import rental.model.ClothingItem;
import rental.model.Payment;
import rental.model.RentalOrder;
import rental.model.ReturnRecord;
import rental.model.User;

import java.util.ArrayList;

public class RentalController {
    private ApiClient apiClient;
    private ArrayList<Category> categories;
    private ArrayList<ClothingItem> clothingList;
    private ArrayList<CartItem> cart;
    private ArrayList<RentalOrder> orders;

    public RentalController(String baseUrl) {
        this.apiClient = new ApiClient(baseUrl);
        this.categories = new ArrayList<Category>();
        this.clothingList = new ArrayList<ClothingItem>();
        this.cart = new ArrayList<CartItem>();
        this.orders = new ArrayList<RentalOrder>();
    }

    public String getBaseUrl() {
        return apiClient.getBaseUrl();
    }

    public void setBaseUrl(String baseUrl) {
        apiClient.setBaseUrl(baseUrl);
    }

    public boolean checkServerConnection() {
        return apiClient.checkHealth();
    }

    public User getCurrentUser() {
        return apiClient.getCurrentUser();
    }

    public boolean isLoggedIn() {
        return apiClient.isLoggedIn();
    }

    public boolean isAdmin() {
        User user = apiClient.getCurrentUser();
        return user != null && user.isAdmin();
    }

    public User login(String email, String password) throws ApiException {
        return apiClient.login(email, password);
    }

    public User register(String fullName, String email, String password, String phone, String address) throws ApiException {
        return apiClient.register(fullName, email, password, phone, address);
    }

    public void logout() {
        apiClient.logout();
        orders.clear();
        cart.clear();
    }

    public void refreshCatalog() throws ApiException {
        this.categories = apiClient.getCategories();
        this.clothingList = apiClient.getClothingItems();
    }

    public void refreshOrders() throws ApiException {
        if (!isLoggedIn()) {
            this.orders = new ArrayList<RentalOrder>();
            return;
        }
        this.orders = apiClient.getOrders();
    }

    public ArrayList<Category> getCategories() {
        return categories;
    }

    public ArrayList<ClothingItem> getClothingList() {
        return clothingList;
    }

    public ArrayList<CartItem> getCart() {
        return cart;
    }

    public ArrayList<RentalOrder> getOrders() {
        return orders;
    }

    public String getCategoryName(long categoryId) {
        for (Category c : categories) {
            if (c.getId() == categoryId) {
                return c.getName();
            }
        }
        return "Category #" + categoryId;
    }

    public ArrayList<ClothingItem> filterClothing(String keyword, long categoryId, boolean onlyInStock) {
        ArrayList<ClothingItem> result = new ArrayList<ClothingItem>();
        String key = (keyword == null) ? "" : keyword.trim().toLowerCase();

        for (ClothingItem item : clothingList) {
            if (!item.isActive()) {
                continue;
            }
            if (onlyInStock && item.getStockQuantity() <= 0) {
                continue;
            }
            if (categoryId > 0 && item.getCategoryId() != categoryId) {
                continue;
            }
            if (!key.isEmpty()) {
                String name = item.getName() == null ? "" : item.getName().toLowerCase();
                String color = item.getColor() == null ? "" : item.getColor().toLowerCase();
                String size = item.getSize() == null ? "" : item.getSize().toLowerCase();
                if (!name.contains(key) && !color.contains(key) && !size.contains(key)) {
                    continue;
                }
            }
            result.add(item);
        }
        return result;
    }

    public ClothingItem findClothingById(long id) {
        for (ClothingItem item : clothingList) {
            if (item.getId() == id) {
                return item;
            }
        }
        return null;
    }

    public void addToCart(ClothingItem item, int quantity) throws ApiException {
        if (item == null) {
            throw new ApiException("Please select an item.");
        }
        if (quantity <= 0) {
            throw new ApiException("Quantity must be greater than 0.");
        }

        for (CartItem existing : cart) {
            if (existing.getItem().getId() == item.getId()) {
                int newQty = existing.getQuantity() + quantity;
                if (newQty > item.getStockQuantity()) {
                    throw new ApiException("Not enough stock. Available: " + item.getStockQuantity());
                }
                existing.setQuantity(newQty);
                return;
            }
        }

        if (quantity > item.getStockQuantity()) {
            throw new ApiException("Not enough stock. Available: " + item.getStockQuantity());
        }
        cart.add(new CartItem(item, quantity));
    }

    public void removeFromCart(int index) {
        if (index >= 0 && index < cart.size()) {
            cart.remove(index);
        }
    }

    public void clearCart() {
        cart.clear();
    }

    public double getCartTotal() {
        double total = 0;
        for (CartItem ci : cart) {
            total += ci.getSubtotal();
        }
        return total;
    }

    public RentalOrder submitOrder(String rentalDate, String expectedReturnDate, String discountCode) throws ApiException {
        if (!isLoggedIn()) {
            throw new ApiException("Please login before placing an order.");
        }
        if (cart.isEmpty()) {
            throw new ApiException("Your cart is empty.");
        }
        RentalOrder created = apiClient.createOrder(rentalDate, expectedReturnDate, discountCode, cart);
        cart.clear();
        refreshCatalog();
        refreshOrders();
        return created;
    }

    public Category createCategory(String name, String description) throws ApiException {
        Category c = apiClient.createCategory(name, description);
        refreshCatalog();
        return c;
    }

    public ClothingItem createClothingItem(long categoryId, String name, String size, String color,
                                           double rentalPrice, int stockQuantity) throws ApiException {
        ClothingItem item = apiClient.createClothingItem(categoryId, name, size, color, rentalPrice, stockQuantity);
        refreshCatalog();
        return item;
    }

    public RentalOrder confirmOrder(long orderId) throws ApiException {
        RentalOrder order = apiClient.confirmOrder(orderId);
        refreshOrders();
        return order;
    }

    public RentalOrder cancelOrder(long orderId) throws ApiException {
        RentalOrder order = apiClient.cancelOrder(orderId);
        refreshCatalog();
        refreshOrders();
        return order;
    }

    public ArrayList<Payment> getPayments(long orderId) throws ApiException {
        return apiClient.getPayments(orderId);
    }

    public Payment recordPayment(long orderId, double amount, String method, String type) throws ApiException {
        return apiClient.recordPayment(orderId, amount, method, type);
    }

    public ArrayList<ReturnRecord> getReturns(long orderId) throws ApiException {
        return apiClient.getReturns(orderId);
    }

    public ReturnRecord recordReturn(long rentalItemId, String actualReturnDate, String condition,
                                     double lateFee, double damageFee) throws ApiException {
        ReturnRecord r = apiClient.recordReturn(rentalItemId, actualReturnDate, condition, lateFee, damageFee);
        refreshCatalog();
        refreshOrders();
        return r;
    }
}
