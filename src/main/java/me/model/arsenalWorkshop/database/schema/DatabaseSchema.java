package me.model.arsenalWorkshop.database.schema;

import javax.sql.DataSource;
import java.sql.SQLException;

public interface DatabaseSchema {

    void initialize(DataSource dataSource) throws SQLException;
}