package me.model.arsenalWorkshop.database.schema;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class SqliteDatabaseSchema implements DatabaseSchema {

    private static final String CREATE_PLAYER_WEAPON_SKINS = """
            CREATE TABLE IF NOT EXISTS player_weapon_skins (
                player_uuid TEXT NOT NULL COLLATE BINARY,
                item_id TEXT NOT NULL COLLATE BINARY,
                acquired_at TEXT NOT NULL DEFAULT (STRFTIME('%Y-%m-%dT%H:%M:%fZ', 'now')),

                PRIMARY KEY (player_uuid, item_id)
            ) WITHOUT ROWID
            """;

    private static final String CREATE_ITEM_ACQUIRED_INDEX = """
            CREATE INDEX IF NOT EXISTS idx_player_weapon_skins_item_acquired
            ON player_weapon_skins(item_id, acquired_at)
            """;

    @Override
    public void initialize(DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(CREATE_PLAYER_WEAPON_SKINS);
            statement.executeUpdate(CREATE_ITEM_ACQUIRED_INDEX);
            statement.execute("PRAGMA optimize");
        }
    }
}