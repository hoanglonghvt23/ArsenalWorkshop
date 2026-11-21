package me.model.arsenalWorkshop.database.schema;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

public final class MySqlDatabaseSchema implements DatabaseSchema {

    private static final String CREATE_PLAYER_WEAPON_SKINS = """
            CREATE TABLE IF NOT EXISTS player_weapon_skins (
                player_uuid CHAR(36) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
                item_id VARCHAR(128) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
                acquired_at TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),

                PRIMARY KEY (player_uuid, item_id),

                INDEX idx_player_weapon_skins_item_acquired (item_id, acquired_at)
            ) ENGINE=InnoDB
              DEFAULT CHARACTER SET utf8mb4
              COLLATE utf8mb4_unicode_ci
            """;

    @Override
    public void initialize(DataSource dataSource) throws SQLException {
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            statement.executeUpdate(CREATE_PLAYER_WEAPON_SKINS);
        }
    }
}