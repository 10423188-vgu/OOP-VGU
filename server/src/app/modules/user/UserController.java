package app.modules.user;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** Backend entry point for callers in the next tier; no UI framework is required. */
public final class UserController {
    private final UserService service;

    public UserController() {
        this.service = new UserService();
    }

    public User register(String fullName, String email, char[] password,
                         String phone, String address) throws SQLException {
        return service.register(fullName, email, password, phone, address);
    }

    public Optional<User> login(String email, char[] password) throws SQLException {
        return service.login(email, password);
    }

    public List<User> listStaff() throws SQLException { return service.listStaff(); }

    public Optional<User> approveStaff(long id) throws SQLException { return service.approveStaff(id); }

    public Optional<User> getProfile(String email, char[] password) throws SQLException {
        return service.getProfile(email, password);
    }

    public Optional<User> updateProfile(long userId, char[] currentPassword,
                                        String fullName, String phone,
                                        String address) throws SQLException {
        return service.updateProfile(userId, currentPassword, fullName, phone, address);
    }

    public boolean changePassword(long userId, char[] currentPassword,
                                  char[] newPassword) throws SQLException {
        return service.changePassword(userId, currentPassword, newPassword);
    }
}
