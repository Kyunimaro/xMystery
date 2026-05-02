package com.xmystery.kn.database;

import com.zaxxer.hikari.HikariDataSource;

/**
 * Strategy for producing a configured HikariDataSource.
 *
 * Implementations: {@link SQLiteProvider}, {@link MySQLProvider}, {@link MariaDBProvider}.
 */
public interface DatabaseProvider {

    HikariDataSource createDataSource();
}
