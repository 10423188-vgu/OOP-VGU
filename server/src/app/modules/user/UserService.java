package app.modules.user;

import java.sql.SQLException;
import java.util.Locale;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

public final class UserService {
    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private final UserRepository repository;

    public UserService() {
        this(new UserRepository());
    }

    UserService(UserRepository repository) {
        this.repository = repository;
    }

    public User register(String fullName, String email, char[] password,
                         String phone, String address) throws SQLException {
        String validName = required(fullName, "fullName", 150);
        String validEmail = normalizeEmail(email);
        validatePassword(password);
        String validPhone = optional(phone, "phone", 30);
        String validAddress = optional(address, "address", 10_000);
        try {
            return repository.create(validName, validEmail, PasswordHasher.hash(password),
                    validPhone, validAddress);
        } catch (SQLException error) {
            if ("23505".equals(error.getSQLState())) {
                throw new IllegalStateException("Email is already registered", error);
            }
            throw error;
        }
    }

    public Optional<User> login(String email, char[] password) throws SQLException {
        String validEmail = normalizeEmail(email);
        if (password == null) {
            throw new IllegalArgumentException("password is required");
        }
        Optional<UserRepository.Credential> credential = repository.findCredentialByEmail(validEmail);
        if (credential.isEmpty() || !PasswordHasher.matches(password, credential.get().passwordHash())) {
            return Optional.empty();
        }
        return Optional.of(credential.get().user());
    }

    public List<User> listStaff() throws SQLException { return repository.listStaff(); }

    public Optional<User> approveStaff(long id) throws SQLException {
        if (id <= 0) throw new IllegalArgumentException("Invalid staff id");
        return repository.approveStaff(id);
    }

    public Optional<User> getProfile(String email, char[] password) throws SQLException {
        return login(email, password);
    }

    public Optional<User> updateProfile(long userId, char[] currentPassword,
                                        String fullName, String phone,
                                        String address) throws SQLException {
        if (userId <= 0 || currentPassword == null) {
            throw new IllegalArgumentException("Valid userId and currentPassword are required");
        }
        String validName = required(fullName, "fullName", 150);
        String validPhone = optional(phone, "phone", 30);
        String validAddress = optional(address, "address", 10_000);
        Optional<UserRepository.Credential> credential = repository.findCredentialById(userId);
        if (credential.isEmpty() || !PasswordHasher.matches(currentPassword,
                credential.get().passwordHash())) {
            return Optional.empty();
        }
        return repository.updateProfile(userId, validName, validPhone, validAddress);
    }

    public boolean changePassword(long userId, char[] currentPassword,
                                  char[] newPassword) throws SQLException {
        if (userId <= 0 || currentPassword == null) {
            throw new IllegalArgumentException("Valid userId and currentPassword are required");
        }
        validatePassword(newPassword);
        Optional<UserRepository.Credential> credential = repository.findCredentialById(userId);
        if (credential.isEmpty() || !PasswordHasher.matches(currentPassword,
                credential.get().passwordHash())) {
            return false;
        }
        return repository.changePassword(userId, credential.get().passwordHash(),
                PasswordHasher.hash(newPassword));
    }

    private static String normalizeEmail(String value) {
        String email = required(value, "email", 255).toLowerCase(Locale.ROOT);
        if (!EMAIL.matcher(email).matches()) {
            throw new IllegalArgumentException("Invalid email");
        }
        return email;
    }

    private static void validatePassword(char[] password) {
        if (password == null || password.length < 8 || password.length > 128) {
            throw new IllegalArgumentException("Password must contain 8 to 128 characters");
        }
    }

    private static String required(String value, String field, int maxLength) {
        if (value == null || value.isBlank() || value.strip().length() > maxLength) {
            throw new IllegalArgumentException(field + " is required and must be at most "
                    + maxLength + " characters");
        }
        return value.strip();
    }

    private static String optional(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            return null;
        }
        if (value.strip().length() > maxLength) {
            throw new IllegalArgumentException(field + " must be at most " + maxLength + " characters");
        }
        return value.strip();
    }
}
