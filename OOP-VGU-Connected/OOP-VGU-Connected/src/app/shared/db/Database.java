package app.shared.db;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

public final class Database {
    private Database() {
    }

    public static Connection getConnection() throws SQLException {
        String url = System.getenv().getOrDefault("DB_URL", "jdbc:postgresql://localhost:5432/rental");
        String user = System.getenv().getOrDefault("DB_USER", "postgres");
        String password = System.getenv("DB_PASSWORD");
        if (password == null) {
            throw new IllegalStateException("Set DB_PASSWORD before connecting to PostgreSQL");
        }
        try {
            Class.forName("org.postgresql.Driver");
        } catch (ClassNotFoundException error) {
            throw new SQLException("PostgreSQL JDBC driver is missing from the classpath", error);
        }
        return DriverManager.getConnection(url, user, password);
    }
}
