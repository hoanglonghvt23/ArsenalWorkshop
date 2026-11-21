package me.model.arsenalWorkshop.database.repository;

import me.model.arsenalWorkshop.database.connection.DatabaseManager;
import me.model.arsenalWorkshop.database.connection.DatabaseType;
import me.model.arsenalWorkshop.player.skin.OwnedWeaponSkin;

import java.sql.*;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;

public final class PlayerSkinRepository {

    private static final String LOAD_SKINS = """
            SELECT item_id, acquired_at
            FROM player_weapon_skins
            WHERE player_uuid = ?
            """;

    private static final String FIND_SKIN = """
            SELECT item_id, acquired_at
            FROM player_weapon_skins
            WHERE player_uuid = ? AND item_id = ?
            """;

    private static final String DELETE_SKIN = """
            DELETE FROM player_weapon_skins
            WHERE player_uuid = ? AND item_id = ?
            """;

    private final DatabaseManager databaseManager;
    private final String insertSkinSql;

    public PlayerSkinRepository(DatabaseManager databaseManager) {
        this.databaseManager = Objects.requireNonNull(databaseManager, "databaseManager");

        this.insertSkinSql = switch (databaseManager.getType()) {
            case MYSQL -> """
                    INSERT IGNORE INTO player_weapon_skins (player_uuid, item_id)
                    VALUES (?, ?)
                    """;

            case SQLITE -> """
                    INSERT OR IGNORE INTO player_weapon_skins (player_uuid, item_id)
                    VALUES (?, ?)
                    """;
        };
    }

    public CompletableFuture<List<OwnedWeaponSkin>> loadSkins(UUID playerId) {
        Objects.requireNonNull(playerId, "playerId");

        if (!databaseManager.isEnabled()) return CompletableFuture.completedFuture(List.of());

        return supplyAsync(() -> {
            List<OwnedWeaponSkin> skins = new ArrayList<>();

            try (Connection connection = databaseManager.getConnection();
                 PreparedStatement statement = connection.prepareStatement(LOAD_SKINS)) {

                statement.setString(1, playerId.toString());

                try (ResultSet resultSet = statement.executeQuery()) {
                    while (resultSet.next()) {
                        skins.add(readSkin(resultSet));
                    }
                }
            }

            return List.copyOf(skins);
        });
    }

    public CompletableFuture<SkinInsertResult> insertSkin(UUID playerId, String itemId) {
        Objects.requireNonNull(playerId, "playerId");
        validateItemId(itemId);

        if (!databaseManager.isEnabled()) {
            return CompletableFuture.failedFuture(new IllegalStateException("Database is disabled."));
        }

        return supplyAsync(() -> {
            try (Connection connection = databaseManager.getConnection()) {
                boolean inserted;

                try (PreparedStatement statement = connection.prepareStatement(insertSkinSql)) {
                    statement.setString(1, playerId.toString());
                    statement.setString(2, itemId);

                    inserted = statement.executeUpdate() > 0;
                }

                try (PreparedStatement statement = connection.prepareStatement(FIND_SKIN)) {
                    statement.setString(1, playerId.toString());
                    statement.setString(2, itemId);

                    try (ResultSet resultSet = statement.executeQuery()) {
                        if (!resultSet.next()) throw new SQLException("Skin row was not found after insert: " + itemId);

                        return new SkinInsertResult(readSkin(resultSet), inserted);
                    }
                }
            }
        });
    }

    public CompletableFuture<Boolean> deleteSkin(UUID playerId, String itemId) {
        Objects.requireNonNull(playerId, "playerId");
        validateItemId(itemId);

        if (!databaseManager.isEnabled()) {
            return CompletableFuture.failedFuture(new IllegalStateException("Database is disabled."));
        }

        return supplyAsync(() -> {
            try (Connection connection = databaseManager.getConnection();
                 PreparedStatement statement = connection.prepareStatement(DELETE_SKIN)) {

                statement.setString(1, playerId.toString());
                statement.setString(2, itemId);

                return statement.executeUpdate() > 0;
            }
        });
    }

    public boolean isEnabled() {
        return databaseManager.isEnabled();
    }

    private OwnedWeaponSkin readSkin(ResultSet resultSet) throws SQLException {
        String itemId = resultSet.getString("item_id");
        Instant acquiredAt = readAcquiredAt(resultSet);

        return new OwnedWeaponSkin(itemId, acquiredAt);
    }

    private Instant readAcquiredAt(ResultSet resultSet) throws SQLException {
        if (databaseManager.getType() == DatabaseType.MYSQL) {
            Timestamp timestamp = resultSet.getTimestamp("acquired_at");

            if (timestamp == null) throw new SQLException("acquired_at cannot be null.");

            return timestamp.toInstant();
        }

        String value = resultSet.getString("acquired_at");

        if (value == null || value.isBlank()) throw new SQLException("acquired_at cannot be null.");

        try {
            return Instant.parse(value);
        } catch (DateTimeParseException exception) {
            throw new SQLException("Invalid SQLite acquired_at value: " + value, exception);
        }
    }

    private <T> CompletableFuture<T> supplyAsync(SqlSupplier<T> supplier) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                return supplier.get();
            } catch (SQLException exception) {
                throw new CompletionException(exception);
            }
        }, databaseManager.getExecutor());
    }

    private void validateItemId(String itemId) {
        Objects.requireNonNull(itemId, "itemId");

        if (itemId.isBlank()) throw new IllegalArgumentException("Skin item ID cannot be blank.");
    }

    @FunctionalInterface
    private interface SqlSupplier<T> {

        T get() throws SQLException;
    }
}