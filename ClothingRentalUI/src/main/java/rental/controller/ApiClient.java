package rental.controller;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;
import rental.model.CartItem;
import rental.model.Category;
import rental.model.ClothingItem;
import rental.model.Payment;
import rental.model.RentalOrder;
import rental.model.ReturnRecord;
import rental.model.User;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.lang.reflect.Type;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

public class ApiClient {
    private String baseUrl;
    private Gson gson;
    private User currentUser;
    private String accessToken;
    private String refreshToken;

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl;
        this.gson = new Gson();
    }

    public String getBaseUrl() {
        return baseUrl;
    }

    public void setBaseUrl(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    public User getCurrentUser() {
        return currentUser;
    }

    public boolean isLoggedIn() {
        return currentUser != null && accessToken != null;
    }

    private String sendRequest(String method, String path, String jsonBody, boolean useAuth) throws ApiException {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(baseUrl + path);
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod(method);
            conn.setConnectTimeout(5000);
            conn.setReadTimeout(10000);
            conn.setRequestProperty("Accept", "application/json");

            if (useAuth && accessToken != null) {
                conn.setRequestProperty("Authorization", "Bearer " + accessToken);
            }

            if (jsonBody != null) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
                byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
                OutputStream os = conn.getOutputStream();
                os.write(bytes);
                os.flush();
                os.close();
            }

            int status = conn.getResponseCode();
            InputStream stream = (status >= 200 && status < 300) ? conn.getInputStream() : conn.getErrorStream();
            String responseText = readStream(stream);

            if (status >= 200 && status < 300) {
                return responseText;
            } else {
                String errorMsg = parseErrorMessage(responseText, status);
                throw new ApiException(status, errorMsg);
            }
        } catch (IOException e) {
            throw new ApiException("Cannot connect to backend at " + baseUrl + ": " + e.getMessage());
        } finally {
            if (conn != null) {
                conn.disconnect();
            }
        }
    }

    private String readStream(InputStream stream) throws IOException {
        if (stream == null) {
            return "";
        }
        BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) {
            sb.append(line);
        }
        reader.close();
        return sb.toString();
    }

    private String parseErrorMessage(String responseText, int status) {
        if (responseText == null || responseText.trim().isEmpty()) {
            return "HTTP error " + status;
        }
        try {
            JsonObject obj = JsonParser.parseString(responseText).getAsJsonObject();
            if (obj.has("error")) {
                return obj.get("error").getAsString();
            }
            if (obj.has("message")) {
                return obj.get("message").getAsString();
            }
        } catch (Exception ignored) {
        }
        return "HTTP " + status + ": " + responseText;
    }

    public boolean checkHealth() {
        try {
            String resp = sendRequest("GET", "/health", null, false);
            return resp.contains("ok");
        } catch (ApiException e) {
            return false;
        }
    }

    public User login(String email, String password) throws ApiException {
        JsonObject body = new JsonObject();
        body.addProperty("email", email);
        body.addProperty("password", password);

        String resp = sendRequest("POST", "/api/users/login", gson.toJson(body), false);
        JsonObject json = JsonParser.parseString(resp).getAsJsonObject();

        this.currentUser = gson.fromJson(json.get("user"), User.class);
        this.accessToken = json.get("accessToken").getAsString();
        if (json.has("refreshToken") && !json.get("refreshToken").isJsonNull()) {
            this.refreshToken = json.get("refreshToken").getAsString();
        }
        return this.currentUser;
    }

    public User register(String fullName, String email, String password, String phone, String address) throws ApiException {
        JsonObject body = new JsonObject();
        body.addProperty("fullName", fullName);
        body.addProperty("email", email);
        body.addProperty("password", password);
        if (phone != null && !phone.trim().isEmpty()) {
            body.addProperty("phone", phone.trim());
        }
        if (address != null && !address.trim().isEmpty()) {
            body.addProperty("address", address.trim());
        }

        String resp = sendRequest("POST", "/api/users/register", gson.toJson(body), false);
        return gson.fromJson(resp, User.class);
    }

    public void logout() {
        if (refreshToken != null) {
            try {
                JsonObject body = new JsonObject();
                body.addProperty("refreshToken", refreshToken);
                sendRequest("POST", "/api/users/logout", gson.toJson(body), false);
            } catch (ApiException ignored) {
            }
        }
        this.currentUser = null;
        this.accessToken = null;
        this.refreshToken = null;
    }

    public ArrayList<Category> getCategories() throws ApiException {
        String resp = sendRequest("GET", "/api/categories", null, false);
        Type listType = new TypeToken<ArrayList<Category>>() {}.getType();
        ArrayList<Category> list = gson.fromJson(resp, listType);
        return list != null ? list : new ArrayList<Category>();
    }

    public Category createCategory(String name, String description) throws ApiException {
        JsonObject body = new JsonObject();
        body.addProperty("name", name);
        if (description != null && !description.trim().isEmpty()) {
            body.addProperty("description", description.trim());
        }
        String resp = sendRequest("POST", "/api/categories", gson.toJson(body), true);
        return gson.fromJson(resp, Category.class);
    }

    public ArrayList<ClothingItem> getClothingItems() throws ApiException {
        String resp = sendRequest("GET", "/api/clothing", null, false);
        Type listType = new TypeToken<ArrayList<ClothingItem>>() {}.getType();
        ArrayList<ClothingItem> list = gson.fromJson(resp, listType);
        return list != null ? list : new ArrayList<ClothingItem>();
    }

    public ClothingItem createClothingItem(long categoryId, String name, String size, String color,
                                           double rentalPrice, int stockQuantity) throws ApiException {
        JsonObject body = new JsonObject();
        body.addProperty("categoryId", categoryId);
        body.addProperty("name", name);
        body.addProperty("size", size);
        body.addProperty("color", color);
        body.addProperty("rentalPrice", rentalPrice);
        body.addProperty("stockQuantity", stockQuantity);

        String resp = sendRequest("POST", "/api/clothing", gson.toJson(body), true);
        return gson.fromJson(resp, ClothingItem.class);
    }

    public ArrayList<RentalOrder> getOrders() throws ApiException {
        String resp = sendRequest("GET", "/api/orders", null, true);
        Type listType = new TypeToken<ArrayList<RentalOrder>>() {}.getType();
        ArrayList<RentalOrder> list = gson.fromJson(resp, listType);
        return list != null ? list : new ArrayList<RentalOrder>();
    }

    public RentalOrder createOrder(String rentalDate, String expectedReturnDate, String discountCode,
                                   ArrayList<CartItem> cartItems) throws ApiException {
        JsonObject body = new JsonObject();
        body.addProperty("rentalDate", rentalDate);
        body.addProperty("expectedReturnDate", expectedReturnDate);
        if (discountCode != null && !discountCode.trim().isEmpty()) {
            body.addProperty("discountCode", discountCode.trim());
        }

        JsonArray itemsArray = new JsonArray();
        for (CartItem cartItem : cartItems) {
            JsonObject itemObj = new JsonObject();
            itemObj.addProperty("clothingId", cartItem.getItem().getId());
            itemObj.addProperty("quantity", cartItem.getQuantity());
            itemsArray.add(itemObj);
        }
        body.add("items", itemsArray);

        String resp = sendRequest("POST", "/api/orders", gson.toJson(body), true);
        return gson.fromJson(resp, RentalOrder.class);
    }

    public RentalOrder confirmOrder(long orderId) throws ApiException {
        String resp = sendRequest("POST", "/api/orders/" + orderId + "/confirm", "{}", true);
        return gson.fromJson(resp, RentalOrder.class);
    }

    public RentalOrder cancelOrder(long orderId) throws ApiException {
        String resp = sendRequest("POST", "/api/orders/" + orderId + "/cancel", "{}", true);
        return gson.fromJson(resp, RentalOrder.class);
    }

    public ArrayList<Payment> getPayments(long orderId) throws ApiException {
        String resp = sendRequest("GET", "/api/orders/" + orderId + "/payments", null, true);
        Type listType = new TypeToken<ArrayList<Payment>>() {}.getType();
        ArrayList<Payment> list = gson.fromJson(resp, listType);
        return list != null ? list : new ArrayList<Payment>();
    }

    public Payment recordPayment(long orderId, double amount, String method, String type) throws ApiException {
        JsonObject body = new JsonObject();
        body.addProperty("orderId", orderId);
        body.addProperty("amount", amount);
        body.addProperty("method", method);
        body.addProperty("type", type);

        String resp = sendRequest("POST", "/api/payments", gson.toJson(body), true);
        return gson.fromJson(resp, Payment.class);
    }

    public ArrayList<ReturnRecord> getReturns(long orderId) throws ApiException {
        String resp = sendRequest("GET", "/api/orders/" + orderId + "/returns", null, true);
        Type listType = new TypeToken<ArrayList<ReturnRecord>>() {}.getType();
        ArrayList<ReturnRecord> list = gson.fromJson(resp, listType);
        return list != null ? list : new ArrayList<ReturnRecord>();
    }

    public ReturnRecord recordReturn(long rentalItemId, String actualReturnDate, String condition,
                                     double lateFee, double damageFee) throws ApiException {
        JsonObject body = new JsonObject();
        body.addProperty("rentalItemId", rentalItemId);
        body.addProperty("actualReturnDate", actualReturnDate);
        body.addProperty("condition", condition);
        body.addProperty("lateFee", lateFee);
        body.addProperty("damageFee", damageFee);

        String resp = sendRequest("POST", "/api/returns", gson.toJson(body), true);
        return gson.fromJson(resp, ReturnRecord.class);
    }
}
