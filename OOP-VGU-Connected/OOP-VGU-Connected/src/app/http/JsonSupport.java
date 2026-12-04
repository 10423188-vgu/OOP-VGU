package app.http;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.OffsetDateTime;

final class JsonSupport {
    private static final int MAX_BODY_BYTES = 1_048_576;
    static final Gson GSON = new GsonBuilder()
            .registerTypeAdapter(LocalDate.class,
                    (JsonSerializer<LocalDate>) (date, type, context) -> new JsonPrimitive(date.toString()))
            .registerTypeAdapter(OffsetDateTime.class,
                    (JsonSerializer<OffsetDateTime>) (date, type, context) -> new JsonPrimitive(date.toString()))
            .create();

    private JsonSupport() { }

    static JsonObject body(HttpExchange exchange) throws IOException {
        String contentType = exchange.getRequestHeaders().getFirst("Content-Type");
        if (contentType == null || !contentType.toLowerCase().startsWith("application/json")) {
            throw new IllegalArgumentException("Content-Type must be application/json");
        }
        byte[] bytes = exchange.getRequestBody().readNBytes(MAX_BODY_BYTES + 1);
        if (bytes.length > MAX_BODY_BYTES) throw new IllegalArgumentException("JSON body is too large");
        JsonElement parsed = JsonParser.parseString(new String(bytes, StandardCharsets.UTF_8));
        if (!parsed.isJsonObject()) throw new IllegalArgumentException("JSON object is required");
        return parsed.getAsJsonObject();
    }

    static String string(JsonObject body, String field) {
        JsonElement value = body.get(field);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException(field + " must be a string");
        }
        return value.getAsString();
    }

    static String optionalString(JsonObject body, String field) {
        JsonElement value = body.get(field);
        if (value == null || value.isJsonNull()) return null;
        return string(body, field);
    }

    static long longValue(JsonObject body, String field) {
        try { return Long.parseLong(stringOrNumber(body, field)); }
        catch (NumberFormatException error) { throw new IllegalArgumentException(field + " must be an integer"); }
    }

    static int intValue(JsonObject body, String field) {
        try { return Integer.parseInt(stringOrNumber(body, field)); }
        catch (NumberFormatException error) { throw new IllegalArgumentException(field + " must be an integer"); }
    }

    static BigDecimal decimal(JsonObject body, String field) {
        try { return new BigDecimal(stringOrNumber(body, field)); }
        catch (NumberFormatException error) { throw new IllegalArgumentException(field + " must be a decimal"); }
    }

    static BigDecimal optionalDecimal(JsonObject body, String field) {
        JsonElement value = body.get(field);
        return value == null || value.isJsonNull() ? BigDecimal.ZERO : decimal(body, field);
    }

    static LocalDate date(JsonObject body, String field) {
        try { return LocalDate.parse(string(body, field)); }
        catch (java.time.format.DateTimeParseException error) {
            throw new IllegalArgumentException(field + " must use YYYY-MM-DD");
        }
    }

    static boolean bool(JsonObject body, String field) {
        String value = stringOrNumber(body, field);
        if (!"true".equals(value) && !"false".equals(value)) {
            throw new IllegalArgumentException(field + " must be true or false");
        }
        return Boolean.parseBoolean(value);
    }

    static JsonArray array(JsonObject body, String field) {
        JsonElement value = body.get(field);
        if (value == null || !value.isJsonArray()) {
            throw new IllegalArgumentException(field + " must be an array");
        }
        return value.getAsJsonArray();
    }

    private static String stringOrNumber(JsonObject body, String field) {
        JsonElement value = body.get(field);
        if (value == null || !value.isJsonPrimitive()) {
            throw new IllegalArgumentException(field + " is required");
        }
        return value.getAsString();
    }
}
