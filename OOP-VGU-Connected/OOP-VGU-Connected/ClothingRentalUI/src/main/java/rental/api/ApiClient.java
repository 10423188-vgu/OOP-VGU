package rental.api;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.google.gson.reflect.TypeToken;

import java.io.IOException;
import java.lang.reflect.Type;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ApiClient {
    private static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDate.class,
                    (JsonSerializer<LocalDate>) (d, t, c) -> new JsonPrimitive(d.toString()))
            .registerTypeAdapter(LocalDate.class,
                    (JsonDeserializer<LocalDate>) (json, t, c) -> LocalDate.parse(json.getAsString()))
            .create();

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();
    private final String baseUrl;
    private volatile Models.AuthTokens tokens;

    public ApiClient() {
        String envUrl = System.getenv("API_URL");
        this.baseUrl = (envUrl == null || envUrl.isBlank()) ? "http://127.0.0.1:8080" : envUrl.replaceAll("/+$", "");
    }

    public String baseUrl() {
        return baseUrl;
    }

    public synchronized Models.AuthTokens tokens() {
        return tokens;
    }

    public synchronized Models.User currentUser() {
        return tokens == null ? null : tokens.user();
    }

    public synchronized void clearSession() {
        tokens = null;
    }

    public boolean isHealthy() {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/health"))
                    .timeout(Duration.ofSeconds(3))
                    .GET()
                    .build();
            HttpResponse<String> res = http.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return res.statusCode() == 200;
        } catch (Exception ex) {
            return false;
        }
    }

    public Models.AuthTokens login(String email, String password) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", email);
        body.put("password", password);
        Models.AuthTokens auth = send("POST", "/api/users/login", body, false, Models.AuthTokens.class);
        synchronized (this) {
            this.tokens = auth;
        }
        return auth;
    }

    public Models.User register(String fullName, String email, String password, String phone, String address) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", fullName);
        body.put("email", email);
        body.put("password", password);
        if (phone != null && !phone.isBlank()) body.put("phone", phone.strip());
        if (address != null && !address.isBlank()) body.put("address", address.strip());
        return send("POST", "/api/users/register", body, false, Models.User.class);
    }

    public void logout() {
        Models.AuthTokens current;
        synchronized (this) {
            current = this.tokens;
            this.tokens = null;
        }
        if (current != null && current.refreshToken() != null) {
            try {
                send("POST", "/api/users/logout", Map.of("refreshToken", current.refreshToken()), false, Map.class);
            } catch (Exception ignored) { }
        }
    }

    public Models.User me() {
        return send("GET", "/api/users/me", null, true, Models.User.class);
    }

    public List<Models.Category> categories() {
        Type type = new TypeToken<List<Models.Category>>() { }.getType();
        return send("GET", "/api/categories", null, false, type);
    }

    public Models.Category createCategory(String name, String description) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("name", name);
        if (description != null && !description.isBlank()) body.put("description", description.strip());
        return send("POST", "/api/categories", body, true, Models.Category.class);
    }

    public List<Models.ClothingItem> clothing() {
        Type type = new TypeToken<List<Models.ClothingItem>>() { }.getType();
        return send("GET", "/api/clothing", null, false, type);
    }

    public Models.ClothingItem createClothing(long categoryId, String name, String size, String color,
                                               BigDecimal rentalPrice, int stockQuantity) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("categoryId", categoryId);
        body.put("name", name);
        body.put("size", size);
        body.put("color", color);
        body.put("rentalPrice", rentalPrice);
        body.put("stockQuantity", stockQuantity);
        return send("POST", "/api/clothing", body, true, Models.ClothingItem.class);
    }

    public Models.Availability availability(long clothingId, LocalDate start, LocalDate end) {
        String path = "/api/clothing/" + clothingId + "/availability?start=" + start + "&end=" + end;
        return send("GET", path, null, false, Models.Availability.class);
    }

    public List<Models.RentalOrder> orders() {
        Type type = new TypeToken<List<Models.RentalOrder>>() { }.getType();
        return send("GET", "/api/orders", null, true, type);
    }

    public Models.RentalOrder createOrder(LocalDate rentalDate, LocalDate expectedReturnDate,
                                          String discountCode, List<Models.DraftLine> lines) {
        List<Map<String, Object>> items = lines.stream()
                .map(line -> Map.<String, Object>of(
                        "clothingId", line.item().id(),
                        "quantity", line.quantity()))
                .toList();
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("rentalDate", rentalDate.toString());
        body.put("expectedReturnDate", expectedReturnDate.toString());
        if (discountCode != null && !discountCode.isBlank()) body.put("discountCode", discountCode.strip());
        body.put("items", items);
        return send("POST", "/api/orders", body, true, Models.RentalOrder.class);
    }

    public Models.RentalOrder confirmOrder(long orderId) {
        return send("POST", "/api/orders/" + orderId + "/confirm", Map.of(), true, Models.RentalOrder.class);
    }

    public Models.RentalOrder cancelOrder(long orderId) {
        return send("POST", "/api/orders/" + orderId + "/cancel", Map.of(), true, Models.RentalOrder.class);
    }

    public List<Models.Payment> orderPayments(long orderId) {
        Type type = new TypeToken<List<Models.Payment>>() { }.getType();
        return send("GET", "/api/orders/" + orderId + "/payments", null, true, type);
    }

    public Models.Payment recordPayment(long orderId, BigDecimal amount, String method, String type) {
        Map<String, Object> body = Map.of(
                "orderId", orderId,
                "amount", amount,
                "method", method,
                "type", type
        );
        return send("POST", "/api/payments", body, true, Models.Payment.class);
    }

    public List<Models.ReturnRecord> orderReturns(long orderId) {
        Type type = new TypeToken<List<Models.ReturnRecord>>() { }.getType();
        return send("GET", "/api/orders/" + orderId + "/returns", null, true, type);
    }

    public Models.ReturnRecord recordReturn(long rentalItemId, LocalDate actualReturnDate, String condition,
                                            BigDecimal lateFee, BigDecimal damageFee) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("rentalItemId", rentalItemId);
        body.put("actualReturnDate", actualReturnDate.toString());
        body.put("condition", condition);
        body.put("lateFee", lateFee == null ? BigDecimal.ZERO : lateFee);
        body.put("damageFee", damageFee == null ? BigDecimal.ZERO : damageFee);
        return send("POST", "/api/returns", body, true, Models.ReturnRecord.class);
    }

    private <T> T send(String method, String path, Object body, boolean authRequired, Type responseType) {
        HttpResponse<String> response = execute(method, path, body, authRequired);
        if (response.statusCode() == 401 && authRequired && tryRefresh()) {
            response = execute(method, path, body, true);
        }
        int status = response.statusCode();
        if (status >= 200 && status < 300) {
            return GSON.fromJson(response.body(), responseType);
        }
        String message = "Request failed (HTTP " + status + ")";
        try {
            Models.ErrorBody err = GSON.fromJson(response.body(), Models.ErrorBody.class);
            if (err != null && err.error() != null && !err.error().isBlank()) {
                message = err.error();
            }
        } catch (Exception ignored) { }
        throw new ApiException(status, message);
    }

    private synchronized boolean tryRefresh() {
        if (tokens == null || tokens.refreshToken() == null) return false;
        try {
            HttpResponse<String> res = execute("POST", "/api/users/refresh",
                    Map.of("refreshToken", tokens.refreshToken()), false);
            if (res.statusCode() == 200) {
                tokens = GSON.fromJson(res.body(), Models.AuthTokens.class);
                return true;
            }
        } catch (Exception ignored) { }
        tokens = null;
        return false;
    }

    private HttpResponse<String> execute(String method, String path, Object body, boolean authRequired) {
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10));
        if (authRequired) {
            Models.AuthTokens current = tokens();
            if (current == null || current.accessToken() == null) {
                throw new ApiException(401, "Please sign in first.");
            }
            builder.header("Authorization", "Bearer " + current.accessToken());
        }
        if ("GET".equals(method)) {
            builder.GET();
        } else {
            String json = body == null ? "{}" : GSON.toJson(body);
            builder.header("Content-Type", "application/json; charset=utf-8");
            builder.method(method, HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8));
        }
        try {
            return http.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException ex) {
            throw new ApiException(0, "Cannot reach backend at " + baseUrl + ". Start the API server (dev.ps1) first.");
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new ApiException(0, "Request interrupted.");
        }
    }
}
