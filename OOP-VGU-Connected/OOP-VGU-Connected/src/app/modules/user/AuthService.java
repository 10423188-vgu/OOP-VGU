package app.modules.user;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

final class AuthService {
    private static final SecureRandom RANDOM = new SecureRandom();
    private final AuthRepository repository = new AuthRepository();
    private final UserRepository users = new UserRepository();

    void ensureSchema() throws SQLException { repository.ensureSchema(); }

    AuthTokens issue(User user) throws SQLException {
        AuthTokens tokens = newTokens(user);
        repository.create(user.id(), hash(tokens.accessToken()), hash(tokens.refreshToken()),
                tokens.accessExpiresAt(), tokens.refreshExpiresAt());
        return tokens;
    }

    Optional<AuthTokens> refresh(String refreshToken) throws SQLException {
        if (!validToken(refreshToken)) return Optional.empty();
        String access = randomToken();
        String refresh = randomToken();
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime accessExpiry = now.plusMinutes(15);
        Optional<AuthRepository.RotatedSession> rotated = repository.rotate(
                hash(refreshToken), hash(access), hash(refresh), accessExpiry);
        if (rotated.isEmpty()) return Optional.empty();
        User user = users.findById(rotated.get().userId()).orElseThrow(
                () -> new IllegalStateException("Session user not found"));
        return Optional.of(new AuthTokens(user, access, refresh, "Bearer",
                rotated.get().accessExpiry(), rotated.get().refreshExpiry()));
    }

    Optional<User> authenticate(String accessToken) throws SQLException {
        return validToken(accessToken)
                ? repository.findUserByAccess(hash(accessToken)) : Optional.empty();
    }

    boolean logout(String refreshToken) throws SQLException {
        return validToken(refreshToken) && repository.revoke(hash(refreshToken));
    }

    private AuthTokens newTokens(User user) {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        return new AuthTokens(user, randomToken(), randomToken(), "Bearer",
                now.plusMinutes(15), now.plusDays(30));
    }

    private static String randomToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean validToken(String token) {
        return token != null && token.matches("[A-Za-z0-9_-]{43}");
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is unavailable", error);
        }
    }
}
