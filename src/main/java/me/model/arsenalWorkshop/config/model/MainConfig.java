package me.model.arsenalWorkshop.config.model;

import me.model.arsenalWorkshop.config.loader.AbstractConfig;
import me.model.arsenalWorkshop.config.loader.ConfigLoader;
import me.model.arsenalWorkshop.database.connection.DatabaseSettings;
import me.model.arsenalWorkshop.database.connection.DatabaseType;
import org.bukkit.configuration.file.FileConfiguration;

import java.nio.file.Path;

public final class MainConfig extends AbstractConfig {

    public MainConfig(ConfigLoader loader) {
        super(loader);
    }

    @Override
    public String getFileName() {
        return "config.yml";
    }

    public DatabaseSettings getDatabaseSettings(Path dataFolder) {
        FileConfiguration config = getConfiguration();

        boolean enabled = config.getBoolean("database.enabled", true);
        DatabaseType type = DatabaseType.fromString(config.getString("database.type", "SQLITE"));

        DatabaseSettings.MySqlSettings mysql = new DatabaseSettings.MySqlSettings(
                config.getString("database.mysql.host", "localhost"),
                config.getInt("database.mysql.port", 3306),
                config.getString("database.mysql.database", "arsenalworkshop"),
                config.getString("database.mysql.username", "root"),
                config.getString("database.mysql.password", ""),
                config.getBoolean("database.mysql.ssl", false),
                config.getInt("database.mysql.pool.maximum_size", 4),
                config.getInt("database.mysql.pool.minimum_idle", 1),
                config.getInt("database.mysql.pool.worker_threads", 2),
                config.getLong("database.mysql.pool.connection_timeout_ms", 10000L)
        );

        Path normalizedDataFolder = dataFolder.toAbsolutePath().normalize();
        String sqliteFileName = config.getString("database.sqlite.file", "database/arsenalworkshop.db");
        Path sqliteFile = normalizedDataFolder.resolve(sqliteFileName).normalize();

        if (!sqliteFile.startsWith(normalizedDataFolder)) throw new IllegalArgumentException("SQLite database file must remain inside the ArsenalWorkshop data folder.");

        DatabaseSettings.SqliteSettings sqlite = new DatabaseSettings.SqliteSettings(
                sqliteFile,
                config.getInt("database.sqlite.busy_timeout_ms", 5000),
                config.getLong("database.sqlite.connection_timeout_ms", 10000L)
        );

        return new DatabaseSettings(enabled, type, mysql, sqlite);
    }

    /** Fraction of bullet damage a netherite armor piece blocks. */
    public double getNetheriteBlockRatio() {
        return getConfiguration().getDouble("armor.netherite.block_ratio", 0.2);
    }

    /** Weapon penetration.armor at or above which netherite blocks nothing. */
    public double getNetheritePenetrationThreshold() {
        return getConfiguration().getDouble("armor.netherite.penetration_threshold", 0.5);
    }

    /** Death message for a player killed by a gun; placeholders {victim}, {killer}, {weapon}. */
    public String getGunDeathMessage() {
        return getConfiguration().getString("messages.death.gun", "{victim} was shot by {killer} using {weapon}");
    }

    /** Extra pixels added to a font image width to get its advance (workshop GUI cursor calibration). */
    public double getWorkshopGuiGlyphExtra() {
        return getConfiguration().getDouble("workshop.gui.glyph_extra", 1.0);
    }

    public String getWorkshopItemId() {
        return getConfiguration().getString("workshop.station.item", "arsenal:workshop");
    }
}