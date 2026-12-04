package app.modules.user;

import java.sql.SQLException;
import java.util.Optional;

public final class AuthController {
    private final AuthService service = new AuthService();

    public void ensureSchema() throws SQLException { service.ensureSchema(); }
    public AuthTokens issue(User user) throws SQLException { return service.issue(user); }
    public Optional<AuthTokens> refresh(String refreshToken) throws SQLException {
        return service.refresh(refreshToken);
    }
    public Optional<User> authenticate(String accessToken) throws SQLException {
        return service.authenticate(accessToken);
    }
    public boolean logout(String refreshToken) throws SQLException {
        return service.logout(refreshToken);
    }
}
