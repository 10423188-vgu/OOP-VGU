package rental.ui;

import java.io.IOException;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/** Talks to the clothing rental API with an admin account's tokens. */
final class ApiClient {
    /** An error the desk can show to staff as-is. */
    static final class ApiException extends RuntimeException {
        final int status;
        ApiException(int status, String message) { super(message); this.status = status; }
    }

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();
    private final String baseUrl;
    private String accessToken;
    private String refreshToken;
    private String signedInAs;
    private String signedInRole;

    ApiClient() {
        String configured = System.getenv("RENTAL_API_URL");
        String url = configured == null || configured.isBlank() ? "http://127.0.0.1:8080" : configured.strip();
        baseUrl = url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    String baseUrl() { return baseUrl; }
    String signedInAs() { return signedInAs; }
    boolean isAdmin() { return "ADMIN".equals(signedInRole); }

    String register(String fullName, String email, char[] password) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("fullName", fullName.strip());
        body.put("email", email.strip());
        body.put("password", new String(password));
        return Json.string(Json.object(send("POST", "/api/users/register", body, false)), "role");
    }

    void login(String email, char[] password) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("email", email.strip());
        body.put("password", new String(password));
        Map<String, Object> tokens;
        try {
            tokens = Json.object(send("POST", "/api/users/login", body, false));
        } catch (ApiException error) {
            if (error.status == 401) throw new ApiException(401, "The email or password is incorrect.");
            throw error;
        }
        Map<String, Object> user = Json.object(tokens.get("user"));
        storeTokens(tokens);
        String role = Json.string(user, "role");
        if (!"ADMIN".equals(role) && !"STAFF".equals(role)) {
            logout();
            throw new ApiException(403, "Your staff account is waiting for administrator approval.");
        }
        signedInAs = Json.string(user, "email");
        signedInRole = role;
    }

    void logout() {
        if (refreshToken == null) return;
        try {
            send("POST", "/api/users/logout", Map.of("refreshToken", refreshToken), false);
        } catch (ApiException ignored) {
            // The session expires on the server anyway.
        }
        accessToken = null;
        refreshToken = null;
    }

    Object get(String path) { return send("GET", path, null, true); }
    Object post(String path, Object body) { return send("POST", path, body, true); }
    Object put(String path, Object body) { return send("PUT", path, body, true); }
    Object delete(String path) { return send("DELETE", path, null, true); }

    private Object send(String method, String path, Object body, boolean retryAfterRefresh) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(15))
                .header("Accept", "application/json");
        if (accessToken != null) request.header("Authorization", "Bearer " + accessToken);
        if (body == null) {
            request.method(method, HttpRequest.BodyPublishers.noBody());
        } else {
            request.header("Content-Type", "application/json");
            request.method(method, HttpRequest.BodyPublishers.ofString(Json.write(body), StandardCharsets.UTF_8));
        }
        HttpResponse<String> response;
        try {
            response = http.send(request.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (ConnectException error) {
            throw new ApiException(0, "Cannot reach the backend at " + baseUrl + ". Start it with .\\server\\dev.ps1 from the project root.");
        } catch (HttpTimeoutException error) {
            throw new ApiException(0, "The backend at " + baseUrl + " did not answer in time.");
        } catch (IOException error) {
            throw new ApiException(0, "Network error talking to " + baseUrl + ": " + error.getMessage());
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new ApiException(0, "The request was interrupted.");
        }

        int status = response.statusCode();
        if (status == 401 && retryAfterRefresh && refresh()) {
            return send(method, path, body, false);
        }
        Object parsed;
        try {
            parsed = response.body().isBlank() ? null : Json.parse(response.body());
        } catch (RuntimeException error) {
            throw new ApiException(status, "The backend sent a reply the desk cannot read (HTTP " + status + ").");
        }
        if (status >= 200 && status < 300) return parsed;
        String message = parsed instanceof Map<?, ?> map && map.get("error") != null
                ? map.get("error").toString() : "Request failed with HTTP " + status;
        if (status == 401 && retryAfterRefresh) message = "Your session has ended. Close the desk and sign in again.";
        throw new ApiException(status, message);
    }

    /** Swaps the refresh token for a new pair; access tokens only last 15 minutes. */
    private boolean refresh() {
        if (refreshToken == null) return false;
        try {
            Object reply = send("POST", "/api/users/refresh", Map.of("refreshToken", refreshToken), false);
            storeTokens(Json.object(reply));
            return true;
        } catch (ApiException error) {
            return false;
        }
    }

    private void storeTokens(Map<String, Object> tokens) {
        accessToken = Json.string(tokens, "accessToken");
        refreshToken = Json.string(tokens, "refreshToken");
    }
}
