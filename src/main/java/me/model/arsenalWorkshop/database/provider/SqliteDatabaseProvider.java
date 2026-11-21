package me.model.arsenalWorkshop.database.provider;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import me.model.arsenalWorkshop.database.connection.DatabaseSettings;
import org.sqlite.SQLiteConfig;
import org.sqlite.SQLiteDataSource;

import java.nio.file.Files;
import java.nio.file.Path;

public final class SqliteDatabaseProvider implements DatabaseProvider {

    @Override
    public HikariDataSource createDataSource(DatabaseSettings settings) throws Exception {
        DatabaseSettings.SqliteSettings sqlite = settings.sqlite();
        Path file = sqlite.file();

        Path parent = file.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        SQLiteConfig sqliteConfig = new SQLiteConfig();

        sqliteConfig.enforceForeignKeys(true);
        sqliteConfig.setJournalMode(SQLiteConfig.JournalMode.WAL);
        sqliteConfig.setSynchronous(SQLiteConfig.SynchronousMode.NORMAL);
        sqliteConfig.setBusyTimeout(sqlite.busyTimeoutMillis());

        SQLiteDataSource sqliteDataSource = new SQLiteDataSource(sqliteConfig);
        sqliteDataSource.setUrl("jdbc:sqlite:" + file);

        HikariConfig hikariConfig = new HikariConfig();

        hikariConfig.setDataSource(sqliteDataSource);
        hikariConfig.setMaximumPoolSize(1);
        hikariConfig.setMinimumIdle(1);
        hikariConfig.setConnectionTimeout(sqlite.connectionTimeoutMillis());

        hikariConfig.setIdleTimeout(0);
        hikariConfig.setMaxLifetime(0);

        hikariConfig.setPoolName("ArsenalWorkshop-SQLite");
        hikariConfig.setAutoCommit(true);

        return new HikariDataSource(hikariConfig);
    }
}