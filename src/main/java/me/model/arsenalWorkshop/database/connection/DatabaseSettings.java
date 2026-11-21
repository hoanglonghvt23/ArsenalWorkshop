package me.model.arsenalWorkshop.database.connection;

import java.nio.file.Path;
import java.util.Objects;

public record DatabaseSettings(boolean enabled, DatabaseType type, MySqlSettings mysql, SqliteSettings sqlite) {
    public DatabaseSettings {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(mysql, "mysql");
        Objects.requireNonNull(sqlite, "sqlite");
    }

    public int workerThreads() {
        return type == DatabaseType.SQLITE ? 1 : mysql.workerThreads();
    }

    public record MySqlSettings(
            String host,
            int port,
            String database,
            String username,
            String password,
            boolean ssl,
            int maximumPoolSize,
            int minimumIdle,
            int workerThreads,
            long connectionTimeoutMillis
    ) {

        public MySqlSettings {
            Objects.requireNonNull(host, "host");
            Objects.requireNonNull(database, "database");
            Objects.requireNonNull(username, "username");
            Objects.requireNonNull(password, "password");

            if (host.isBlank()) throw new IllegalArgumentException("MySQL host cannot be empty.");
            if (port < 1 || port > 65535) throw new IllegalArgumentException("MySQL port must be between 1 and 65535.");
            if (database.isBlank()) throw new IllegalArgumentException("MySQL database cannot be empty.");
            if (maximumPoolSize < 1) throw new IllegalArgumentException("MySQL maximum pool size must be at least 1.");
            if (minimumIdle < 0 || minimumIdle > maximumPoolSize) throw new IllegalArgumentException("MySQL minimum idle must be between 0 and maximum pool size.");
            if (workerThreads < 1) throw new IllegalArgumentException("Database worker threads must be at least 1.");
            if (connectionTimeoutMillis < 250) throw new IllegalArgumentException("Connection timeout must be at least 250 milliseconds.");
        }
    }

    public record SqliteSettings(Path file, int busyTimeoutMillis, long connectionTimeoutMillis) {
        public SqliteSettings {
            Objects.requireNonNull(file, "file");

            file = file.toAbsolutePath().normalize();

            if (busyTimeoutMillis < 0) throw new IllegalArgumentException("SQLite busy timeout cannot be negative.");
            if (connectionTimeoutMillis < 250) throw new IllegalArgumentException("Connection timeout must be at least 250 milliseconds.");
        }
    }
}