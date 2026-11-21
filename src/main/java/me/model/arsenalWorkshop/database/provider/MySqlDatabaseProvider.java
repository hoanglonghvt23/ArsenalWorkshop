package me.model.arsenalWorkshop.database.provider;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import me.model.arsenalWorkshop.database.connection.DatabaseSettings;

public final class MySqlDatabaseProvider implements DatabaseProvider {

    @Override
    public HikariDataSource createDataSource(DatabaseSettings settings) {
        DatabaseSettings.MySqlSettings mysql = settings.mysql();

        String sslMode = mysql.ssl() ? "REQUIRED" : "DISABLED";
        String jdbcUrl = "jdbc:mysql://" + mysql.host() + ":" + mysql.port() + "/" + mysql.database()
                + "?sslMode=" + sslMode
                + "&connectionTimeZone=UTC"
                + "&forceConnectionTimeZoneToSession=true";

        HikariConfig config = new HikariConfig();

        config.setJdbcUrl(jdbcUrl);
        config.setUsername(mysql.username());
        config.setPassword(mysql.password());

        config.setMaximumPoolSize(mysql.maximumPoolSize());
        config.setMinimumIdle(mysql.minimumIdle());
        config.setConnectionTimeout(mysql.connectionTimeoutMillis());

        config.setPoolName("ArsenalWorkshop-MySQL");
        config.setAutoCommit(true);

        config.addDataSourceProperty("cachePrepStmts", "true");
        config.addDataSourceProperty("prepStmtCacheSize", "250");
        config.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        config.addDataSourceProperty("useServerPrepStmts", "true");
        config.addDataSourceProperty("rewriteBatchedStatements", "true");

        return new HikariDataSource(config);
    }
}