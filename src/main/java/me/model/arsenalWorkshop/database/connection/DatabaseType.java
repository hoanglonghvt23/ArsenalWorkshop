package me.model.arsenalWorkshop.database.connection;

import java.util.Locale;

public enum DatabaseType {
    MYSQL,
    SQLITE;

    public static DatabaseType fromString(String value) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException("Database type cannot be empty.");

        try {
            return valueOf(value.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Unsupported database type: " + value, exception);
        }
    }
}