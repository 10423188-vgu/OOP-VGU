package app.http;

import app.modules.catalog.CatalogController;
import app.modules.customer.CustomerController;
import app.modules.discount.DiscountController;
import app.modules.payment.PaymentController;
import app.modules.rental.RentalController;
import app.modules.rental.RentalSelection;
import app.modules.returns.ReturnController;
import app.modules.user.User;
import app.modules.user.UserController;
import app.modules.user.AuthController;
import app.shared.db.Database;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Executors;

public final class ApiServer {
    private final UserController users = new UserController();
    private final AuthController auth = new AuthController();
    private final CatalogController catalog = new CatalogController();
    private final CustomerController customers = new CustomerController();
    private final DiscountController discounts = new DiscountController();
    private final RentalController rentals = new RentalController();
    private final PaymentController payments = new PaymentController();
    private final ReturnController returns = new ReturnController();
    private final String corsOrigin = System.getenv().getOrDefault("CORS_ORIGIN", "http://localhost:5173");

    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("HTTP_PORT", "8080"));
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Invalid HTTP_PORT");
        try (Connection connection = Database.getConnection()) {
            if (!connection.isValid(2)) throw new SQLException("Database connection is not valid");
        }
        ApiServer app = new ApiServer();
        app.auth.ensureSchema();
        app.customers.ensureSchema();
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/", app::handle);
        server.setExecutor(Executors.newFixedThreadPool(8));
        server.start();
        System.out.println("Clothing rental API listening at http://127.0.0.1:" + port);
    }

    private void handle(HttpExchange exchange) throws IOException {
        try {
            String origin = exchange.getRequestHeaders().getFirst("Origin");
            if (corsOrigin.equals(origin)) {
                exchange.getResponseHeaders().set("Access-Control-Allow-Origin", corsOrigin);
                exchange.getResponseHeaders().set("Vary", "Origin");
                exchange.getResponseHeaders().set("Access-Control-Allow-Headers", "Authorization, Content-Type");
                exchange.getResponseHeaders().set("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
            }
            if ("OPTIONS".equals(exchange.getRequestMethod())) {
                exchange.sendResponseHeaders(204, -1);
                return;
            }
            route(exchange);
        } catch (HttpError error) {
            send(exchange, error.status, Map.of("error", error.getMessage()));
        } catch (IllegalArgumentException | JsonParseException | DateTimeParseException error) {
            send(exchange, 400, Map.of("error", error.getMessage()));
        } catch (IllegalStateException error) {
            send(exchange, 409, Map.of("error", error.getMessage()));
        } catch (SQLException error) {
            String state = error.getSQLState();
            if ("23505".equals(state)) send(exchange, 409, Map.of("error", "Duplicate record"));
            else if ("23503".equals(state) || "23514".equals(state)
                    || "22001".equals(state) || "22003".equals(state)) {
                send(exchange, 400, Map.of("error", "Invalid database reference or value"));
            } else {
                error.printStackTrace();
                send(exchange, 500, Map.of("error", "Database error"));
            }
        } catch (Exception error) {
            error.printStackTrace();
            send(exchange, 500, Map.of("error", "Internal server error"));
        } finally {
            exchange.close();
        }
    }

    private void route(HttpExchange exchange) throws Exception {
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String[] parts = path.split("/");

        if ("/health".equals(path) && "GET".equals(method)) {
            send(exchange, 200, Map.of("status", "ok"));
            return;
        }
        if (parts.length < 3 || !"api".equals(parts[1])) throw new HttpError(404, "Not found");

        switch (parts[2]) {
            case "users" -> userRoutes(exchange, method, parts);
            case "customers" -> customerRoutes(exchange, method, parts);
            case "categories" -> categoryRoutes(exchange, method, parts);
            case "clothing" -> clothingRoutes(exchange, method, parts);
            case "discounts" -> discountRoutes(exchange, method, parts);
            case "orders" -> orderRoutes(exchange, method, parts);
            case "payments" -> paymentRoutes(exchange, method, parts);
            case "returns" -> returnRoutes(exchange, method, parts);
            default -> throw new HttpError(404, "Not found");
        }
    }

    private void userRoutes(HttpExchange exchange, String method, String[] parts) throws Exception {
        if (parts.length == 4 && "register".equals(parts[3]) && "POST".equals(method)) {
            JsonObject data = JsonSupport.body(exchange);
            char[] password = JsonSupport.string(data, "password").toCharArray();
            try {
                send(exchange, 201, users.register(JsonSupport.string(data, "fullName"),
                        JsonSupport.string(data, "email"), password,
                        JsonSupport.optionalString(data, "phone"),
                        JsonSupport.optionalString(data, "address")));
            } finally { Arrays.fill(password, '\0'); }
            return;
        }
        if (parts.length == 4 && "login".equals(parts[3]) && "POST".equals(method)) {
            JsonObject data = JsonSupport.body(exchange);
            char[] password = JsonSupport.string(data, "password").toCharArray();
            try {
                User user = users.login(JsonSupport.string(data, "email"), password)
                        .orElseThrow(() -> unauthorized(exchange));
                send(exchange, 200, auth.issue(user));
            } finally { Arrays.fill(password, '\0'); }
            return;
        }
        if (parts.length == 4 && "staff".equals(parts[3]) && "GET".equals(method)) {
            requireAdmin(authenticate(exchange));
            send(exchange, 200, users.listStaff());
            return;
        }
        if (parts.length == 6 && "staff".equals(parts[3])
                && "approve".equals(parts[5]) && "POST".equals(method)) {
            requireAdmin(authenticate(exchange));
            send(exchange, 200, users.approveStaff(id(parts[4]))
                    .orElseThrow(() -> new HttpError(409, "Staff account is not pending")));
            return;
        }
        if (parts.length == 4 && "refresh".equals(parts[3]) && "POST".equals(method)) {
            String token = JsonSupport.string(JsonSupport.body(exchange), "refreshToken");
            send(exchange, 200, auth.refresh(token).orElseThrow(() -> unauthorized(exchange)));
            return;
        }
        if (parts.length == 4 && "logout".equals(parts[3]) && "POST".equals(method)) {
            String token = JsonSupport.string(JsonSupport.body(exchange), "refreshToken");
            if (!auth.logout(token)) throw unauthorized(exchange);
            send(exchange, 200, Map.of("status", "logged_out"));
            return;
        }
        if (parts.length == 4 && "me".equals(parts[3])) {
            User user = authenticate(exchange);
            if ("GET".equals(method)) {
                send(exchange, 200, user);
                return;
            }
            if ("PUT".equals(method)) {
                JsonObject data = JsonSupport.body(exchange);
                char[] password = JsonSupport.string(data, "currentPassword").toCharArray();
                try {
                    User updated = users.updateProfile(user.id(), password,
                            JsonSupport.string(data, "fullName"),
                            JsonSupport.optionalString(data, "phone"),
                            JsonSupport.optionalString(data, "address"))
                            .orElseThrow(() -> unauthorized(exchange));
                    send(exchange, 200, updated);
                } finally { Arrays.fill(password, '\0'); }
                return;
            }
        }
        if (parts.length == 5 && "me".equals(parts[3]) && "password".equals(parts[4])
                && "PUT".equals(method)) {
            User user = authenticate(exchange);
            JsonObject data = JsonSupport.body(exchange);
            char[] current = JsonSupport.string(data, "currentPassword").toCharArray();
            char[] replacement = JsonSupport.string(data, "newPassword").toCharArray();
            try {
                if (!users.changePassword(user.id(), current, replacement)) throw unauthorized(exchange);
                send(exchange, 200, Map.of("status", "updated"));
            } finally {
                Arrays.fill(current, '\0');
                Arrays.fill(replacement, '\0');
            }
            return;
        }
        throw new HttpError(404, "Not found");
    }

    private void customerRoutes(HttpExchange exchange, String method, String[] parts) throws Exception {
        requireStaff(authenticate(exchange));
        if (parts.length == 3) {
            if ("GET".equals(method)) { send(exchange, 200, customers.list()); return; }
            if ("POST".equals(method)) {
                JsonObject data = JsonSupport.body(exchange);
                send(exchange, 201, customers.create(JsonSupport.string(data, "fullName"),
                        JsonSupport.string(data, "phone")));
                return;
            }
        }
        if (parts.length == 4) {
            long customerId = id(parts[3]);
            if ("PUT".equals(method)) {
                JsonObject data = JsonSupport.body(exchange);
                send(exchange, 200, customers.update(customerId, JsonSupport.string(data, "fullName"),
                        JsonSupport.string(data, "phone"))
                        .orElseThrow(() -> new HttpError(404, "Customer not found")));
                return;
            }
            if ("DELETE".equals(method)) {
                if (!customers.delete(customerId)) throw new HttpError(404, "Customer not found");
                send(exchange, 200, Map.of("status", "deleted"));
                return;
            }
        }
        throw new HttpError(404, "Not found");
    }

    private void categoryRoutes(HttpExchange exchange, String method, String[] parts) throws Exception {
        if (parts.length == 3) {
            if ("GET".equals(method)) { send(exchange, 200, catalog.categories()); return; }
            if ("POST".equals(method)) {
                requireAdmin(authenticate(exchange));
                JsonObject data = JsonSupport.body(exchange);
                send(exchange, 201, catalog.createCategory(JsonSupport.string(data, "name"),
                        JsonSupport.optionalString(data, "description")));
                return;
            }
        }
        if (parts.length == 4 && "PUT".equals(method)) {
            requireAdmin(authenticate(exchange));
            JsonObject data = JsonSupport.body(exchange);
            send(exchange, 200, catalog.updateCategory(id(parts[3]), JsonSupport.string(data, "name"),
                    JsonSupport.optionalString(data, "description"))
                    .orElseThrow(() -> new HttpError(404, "Category not found")));
            return;
        }
        throw new HttpError(404, "Not found");
    }

    private void clothingRoutes(HttpExchange exchange, String method, String[] parts) throws Exception {
        if (parts.length == 3) {
            if ("GET".equals(method)) {
                String inactive = optionalQueryParam(exchange, "includeInactive");
                if (inactive != null && !"true".equals(inactive) && !"false".equals(inactive)) {
                    throw new IllegalArgumentException("includeInactive must be true or false");
                }
                boolean includeInactive = "true".equals(inactive);
                if (includeInactive) requireStaff(authenticate(exchange));
                send(exchange, 200, catalog.clothing(includeInactive));
                return;
            }
            if ("POST".equals(method)) {
                requireAdmin(authenticate(exchange));
                JsonObject data = JsonSupport.body(exchange);
                send(exchange, 201, catalog.createClothing(JsonSupport.longValue(data, "categoryId"),
                        JsonSupport.string(data, "name"), JsonSupport.string(data, "size"),
                        JsonSupport.string(data, "color"), JsonSupport.decimal(data, "rentalPrice"),
                        JsonSupport.intValue(data, "stockQuantity")));
                return;
            }
        }
        if (parts.length == 4) {
            long id = id(parts[3]);
            if ("GET".equals(method)) {
                send(exchange, 200, catalog.findClothing(id, false)
                        .orElseThrow(() -> new HttpError(404, "Clothing not found")));
                return;
            }
            if ("PUT".equals(method)) {
                requireAdmin(authenticate(exchange));
                JsonObject data = JsonSupport.body(exchange);
                send(exchange, 200, catalog.updateClothing(id, JsonSupport.longValue(data, "categoryId"),
                        JsonSupport.string(data, "name"), JsonSupport.string(data, "size"),
                        JsonSupport.string(data, "color"), JsonSupport.decimal(data, "rentalPrice"),
                        JsonSupport.intValue(data, "stockQuantity"), JsonSupport.bool(data, "active"))
                        .orElseThrow(() -> new HttpError(404, "Clothing not found")));
                return;
            }
        }
        if (parts.length == 5 && "availability".equals(parts[4]) && "GET".equals(method)) {
            long clothingId = id(parts[3]);
            LocalDate start = LocalDate.parse(queryParam(exchange, "start"));
            LocalDate end = LocalDate.parse(queryParam(exchange, "end"));
            send(exchange, 200, rentals.availability(clothingId, start, end)
                    .orElseThrow(() -> new HttpError(404, "Clothing not found")));
            return;
        }
        throw new HttpError(404, "Not found");
    }

    private void discountRoutes(HttpExchange exchange, String method, String[] parts) throws Exception {
        User actor = authenticate(exchange);
        requireStaff(actor);
        if (parts.length == 3 && "GET".equals(method)) {
            send(exchange, 200, discounts.list());
            return;
        }
        if (parts.length == 3 && "POST".equals(method)) {
            requireAdmin(actor);
            JsonObject data = JsonSupport.body(exchange);
            send(exchange, 201, discounts.create(JsonSupport.string(data, "code"),
                    JsonSupport.decimal(data, "percent"), JsonSupport.date(data, "expiryDate")));
            return;
        }
        if (parts.length == 4 && "PUT".equals(method)) {
            requireAdmin(actor);
            JsonObject data = JsonSupport.body(exchange);
            send(exchange, 200, discounts.update(id(parts[3]), JsonSupport.decimal(data, "percent"),
                    JsonSupport.date(data, "expiryDate"), JsonSupport.bool(data, "active"))
                    .orElseThrow(() -> new HttpError(404, "Discount not found")));
            return;
        }
        throw new HttpError(404, "Not found");
    }

    private void orderRoutes(HttpExchange exchange, String method, String[] parts) throws Exception {
        requireStaff(authenticate(exchange));
        if (parts.length == 3) {
            if ("GET".equals(method)) { send(exchange, 200, rentals.list()); return; }
            if ("POST".equals(method)) {
                JsonObject data = JsonSupport.body(exchange);
                long customerId = JsonSupport.longValue(data, "customerId");
                List<RentalSelection> selections = new ArrayList<>();
                for (JsonElement element : JsonSupport.array(data, "items")) {
                    if (!element.isJsonObject()) throw new IllegalArgumentException("Each item must be an object");
                    JsonObject item = element.getAsJsonObject();
                    selections.add(new RentalSelection(JsonSupport.longValue(item, "clothingId"),
                            JsonSupport.intValue(item, "quantity")));
                }
                send(exchange, 201, rentals.create(customerId, JsonSupport.date(data, "rentalDate"),
                        JsonSupport.date(data, "expectedReturnDate"),
                        JsonSupport.optionalString(data, "discountCode"), selections));
                return;
            }
        }
        if (parts.length >= 4) {
            long orderId = id(parts[3]);
            if (parts.length == 4 && "GET".equals(method)) {
                send(exchange, 200, rentals.find(orderId)
                        .orElseThrow(() -> new HttpError(404, "Order not found")));
                return;
            }
            if (parts.length == 5) {
                switch (parts[4]) {
                    case "confirm" -> {
                        requireMethod(method, "POST");
                        send(exchange, 200, rentals.confirm(orderId)
                                .orElseThrow(() -> new HttpError(409, "Order cannot be confirmed")));
                        return;
                    }
                    case "cancel" -> {
                        requireMethod(method, "POST");
                        send(exchange, 200, rentals.cancel(orderId)
                                .orElseThrow(() -> new HttpError(409, "Order cannot be cancelled")));
                        return;
                    }
                    case "payments" -> {
                        requireMethod(method, "GET");
                        requireVisibleOrder(orderId);
                        send(exchange, 200, payments.list(orderId));
                        return;
                    }
                    case "returns" -> {
                        requireMethod(method, "GET");
                        requireVisibleOrder(orderId);
                        send(exchange, 200, returns.list(orderId));
                        return;
                    }
                }
            }
        }
        throw new HttpError(404, "Not found");
    }

    private void paymentRoutes(HttpExchange exchange, String method, String[] parts) throws Exception {
        if (parts.length != 3 || !"POST".equals(method)) throw new HttpError(404, "Not found");
        requireStaff(authenticate(exchange));
        JsonObject data = JsonSupport.body(exchange);
        send(exchange, 201, payments.record(JsonSupport.longValue(data, "orderId"),
                JsonSupport.decimal(data, "amount"), JsonSupport.string(data, "method"),
                JsonSupport.string(data, "type")));
    }

    private void returnRoutes(HttpExchange exchange, String method, String[] parts) throws Exception {
        if (parts.length != 3 || !"POST".equals(method)) throw new HttpError(404, "Not found");
        requireStaff(authenticate(exchange));
        JsonObject data = JsonSupport.body(exchange);
        send(exchange, 201, returns.record(JsonSupport.longValue(data, "rentalItemId"),
                JsonSupport.date(data, "actualReturnDate"), JsonSupport.string(data, "condition"),
                JsonSupport.optionalDecimal(data, "lateFee"),
                JsonSupport.optionalDecimal(data, "damageFee")));
    }

    private User authenticate(HttpExchange exchange) throws SQLException {
        String header = exchange.getRequestHeaders().getFirst("Authorization");
        if (header == null || !header.startsWith("Bearer ")) throw unauthorized(exchange);
        return auth.authenticate(header.substring(7)).orElseThrow(() -> unauthorized(exchange));
    }

    private HttpError unauthorized(HttpExchange exchange) {
        exchange.getResponseHeaders().set("WWW-Authenticate", "Bearer realm=\"rental\"");
        return new HttpError(401, "Invalid or missing token");
    }

    private void requireAdmin(User user) {
        if (user.role() != User.Role.ADMIN) throw new HttpError(403, "Admin account required");
    }

    private void requireStaff(User user) {
        if (user.role() != User.Role.ADMIN && user.role() != User.Role.STAFF) {
            throw new HttpError(403, "Staff approval required");
        }
    }

    private void requireVisibleOrder(long orderId) throws SQLException {
        if (rentals.find(orderId).isEmpty()) {
            throw new HttpError(404, "Order not found");
        }
    }

    private void requireMethod(String actual, String expected) {
        if (!expected.equals(actual)) throw new HttpError(405, "Method not allowed");
    }

    private long id(String value) {
        try {
            long id = Long.parseLong(value);
            if (id <= 0) throw new NumberFormatException();
            return id;
        } catch (NumberFormatException error) {
            throw new IllegalArgumentException("Invalid id");
        }
    }

    private String queryParam(HttpExchange exchange, String name) {
        String value = optionalQueryParam(exchange, name);
        if (value != null) return value;
        throw new IllegalArgumentException("Missing query parameter: " + name);
    }

    private String optionalQueryParam(HttpExchange exchange, String name) {
        String raw = exchange.getRequestURI().getRawQuery();
        if (raw != null) {
            for (String pair : raw.split("&")) {
                String[] pieces = pair.split("=", 2);
                if (URLDecoder.decode(pieces[0], StandardCharsets.UTF_8).equals(name) && pieces.length == 2) {
                    return URLDecoder.decode(pieces[1], StandardCharsets.UTF_8);
                }
            }
        }
        return null;
    }

    private void send(HttpExchange exchange, int status, Object body) throws IOException {
        byte[] data = JsonSupport.GSON.toJson(body).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, data.length);
        try (var output = exchange.getResponseBody()) { output.write(data); }
        System.out.printf("%s %s -> %d%n", exchange.getRequestMethod(),
                exchange.getRequestURI().getPath(), status);
    }

    private static final class HttpError extends RuntimeException {
        final int status;
        HttpError(int status, String message) { super(message); this.status = status; }
    }
}
