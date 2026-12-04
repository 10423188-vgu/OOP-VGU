package app.modules.user;

import app.shared.db.Database;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Optional;

final class AuthRepository {
    record RotatedSession(long userId, OffsetDateTime accessExpiry,
                          OffsetDateTime refreshExpiry) { }

    void ensureSchema() throws SQLException {
        String table = "CREATE TABLE IF NOT EXISTS auth_sessions ("
                + "session_id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY, "
                + "user_id BIGINT NOT NULL REFERENCES users(user_id) ON DELETE CASCADE, "
                + "access_token_hash CHAR(64) NOT NULL UNIQUE, "
                + "refresh_token_hash CHAR(64) NOT NULL UNIQUE, "
                + "access_expires_at TIMESTAMPTZ NOT NULL, "
                + "refresh_expires_at TIMESTAMPTZ NOT NULL, "
                + "revoked_at TIMESTAMPTZ, "
                + "created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP)";
        String history = "CREATE TABLE IF NOT EXISTS auth_refresh_history ("
                + "refresh_token_hash CHAR(64) PRIMARY KEY, "
                + "session_id BIGINT NOT NULL REFERENCES auth_sessions(session_id) ON DELETE CASCADE, "
                + "used_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP)";
        String[] setupSql = {
                table,
                "UPDATE auth_sessions SET refresh_expires_at = LEAST(refresh_expires_at, "
                        + "created_at + INTERVAL '30 days'), "
                        + "access_expires_at = LEAST(access_expires_at, created_at + INTERVAL '30 days') "
                        + "WHERE refresh_expires_at > created_at + INTERVAL '30 days' "
                        + "OR access_expires_at > created_at + INTERVAL '30 days'",
                "CREATE INDEX IF NOT EXISTS idx_auth_sessions_user_id ON auth_sessions(user_id)",
                "CREATE INDEX IF NOT EXISTS idx_auth_sessions_refresh_expires_at "
                        + "ON auth_sessions(refresh_expires_at)",
                history,
                "CREATE INDEX IF NOT EXISTS idx_auth_refresh_history_session_id "
                        + "ON auth_refresh_history(session_id)"
        };
        try (Connection connection = Database.getConnection()) {
            for (String sql : setupSql) {
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.execute();
                }
            }
        }
    }

    void create(long userId, String accessHash, String refreshHash,
                OffsetDateTime accessExpiry, OffsetDateTime refreshExpiry) throws SQLException {
        String sql = "INSERT INTO auth_sessions (user_id, access_token_hash, refresh_token_hash, "
                + "access_expires_at, refresh_expires_at) VALUES (?, ?, ?, ?, ?)";
        try (Connection connection = Database.getConnection()) {
            cleanup(connection);
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                statement.setLong(1, userId);
                statement.setString(2, accessHash);
                statement.setString(3, refreshHash);
                statement.setObject(4, accessExpiry);
                statement.setObject(5, refreshExpiry);
                statement.executeUpdate();
            }
        }
    }

    private void cleanup(Connection connection) throws SQLException {
        String sql = "DELETE FROM auth_sessions WHERE refresh_expires_at <= CURRENT_TIMESTAMP "
                + "OR revoked_at < CURRENT_TIMESTAMP - INTERVAL '30 days'";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.executeUpdate();
        }
    }

    Optional<User> findUserByAccess(String accessHash) throws SQLException {
        String sql = "SELECT u.user_id, u.full_name, u.email, u.phone, u.address, u.role, "
                + "u.created_at FROM auth_sessions s JOIN users u ON u.user_id = s.user_id "
                + "WHERE s.access_token_hash = ? AND s.revoked_at IS NULL "
                + "AND s.access_expires_at > CURRENT_TIMESTAMP "
                + "AND s.refresh_expires_at > CURRENT_TIMESTAMP";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, accessHash);
            try (ResultSet result = statement.executeQuery()) {
                return result.next() ? Optional.of(UserRepository.mapUser(result)) : Optional.empty();
            }
        }
    }

    Optional<RotatedSession> rotate(String oldRefreshHash, String newAccessHash,
                                    String newRefreshHash, OffsetDateTime accessExpiry)
            throws SQLException {
        String sql = "UPDATE auth_sessions SET access_token_hash = ?, refresh_token_hash = ?, "
                + "access_expires_at = LEAST(?, refresh_expires_at) "
                + "WHERE refresh_token_hash = ? AND revoked_at IS NULL "
                + "AND refresh_expires_at > CURRENT_TIMESTAMP "
                + "RETURNING session_id, user_id, access_expires_at, refresh_expires_at";
        try (Connection connection = Database.getConnection()) {
            connection.setAutoCommit(false);
            try {
                RotatedSession rotated = null;
                long sessionId = 0;
                try (PreparedStatement statement = connection.prepareStatement(sql)) {
                    statement.setString(1, newAccessHash);
                    statement.setString(2, newRefreshHash);
                    statement.setObject(3, accessExpiry);
                    statement.setString(4, oldRefreshHash);
                    try (ResultSet result = statement.executeQuery()) {
                        if (result.next()) {
                            sessionId = result.getLong("session_id");
                            rotated = new RotatedSession(result.getLong("user_id"),
                                    result.getObject("access_expires_at", OffsetDateTime.class),
                                    result.getObject("refresh_expires_at", OffsetDateTime.class));
                        }
                    }
                }
                if (rotated == null) {
                    revokeReplayedSession(connection, oldRefreshHash);
                } else {
                    rememberUsedToken(connection, oldRefreshHash, sessionId);
                }
                connection.commit();
                return Optional.ofNullable(rotated);
            } catch (SQLException | RuntimeException error) {
                connection.rollback();
                throw error;
            }
        }
    }

    private void rememberUsedToken(Connection connection, String hash, long sessionId)
            throws SQLException {
        String sql = "INSERT INTO auth_refresh_history (refresh_token_hash, session_id) VALUES (?, ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, hash);
            statement.setLong(2, sessionId);
            statement.executeUpdate();
        }
    }

    private void revokeReplayedSession(Connection connection, String hash) throws SQLException {
        String sql = "UPDATE auth_sessions SET revoked_at = CURRENT_TIMESTAMP "
                + "WHERE session_id = (SELECT session_id FROM auth_refresh_history "
                + "WHERE refresh_token_hash = ?) AND revoked_at IS NULL";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, hash);
            statement.executeUpdate();
        }
    }

    boolean revoke(String refreshHash) throws SQLException {
        String sql = "UPDATE auth_sessions SET revoked_at = CURRENT_TIMESTAMP "
                + "WHERE refresh_token_hash = ? AND revoked_at IS NULL";
        try (Connection connection = Database.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, refreshHash);
            return statement.executeUpdate() == 1;
        }
    }

    void revokeAll(Connection connection, long userId) throws SQLException {
        String sql = "UPDATE auth_sessions SET revoked_at = CURRENT_TIMESTAMP "
                + "WHERE user_id = ? AND revoked_at IS NULL";
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setLong(1, userId);
            statement.executeUpdate();
        }
    }
}
