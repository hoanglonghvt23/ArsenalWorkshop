package me.model.arsenalWorkshop.database.provider;

import com.zaxxer.hikari.HikariDataSource;
import me.model.arsenalWorkshop.database.connection.DatabaseSettings;

public interface DatabaseProvider {

    HikariDataSource createDataSource(DatabaseSettings settings) throws Exception;
}