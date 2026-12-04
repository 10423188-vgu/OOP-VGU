package app.modules.user;

import java.time.OffsetDateTime;

public record AuthTokens(User user, String accessToken, String refreshToken, String tokenType,
                         OffsetDateTime accessExpiresAt, OffsetDateTime refreshExpiresAt) { }
