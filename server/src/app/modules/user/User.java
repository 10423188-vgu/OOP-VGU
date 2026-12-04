package app.modules.user;

import java.time.OffsetDateTime;

public record User(long id, String fullName, String email, String phone,
                   String address, Role role, OffsetDateTime createdAt) {
    public enum Role { ADMIN, STAFF, STAFF_PENDING }
}
