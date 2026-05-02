package com.xmystery.kn.database;

import com.xmystery.kn.xMystery;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Reuses the {@code database.mysql.*} block but talks to MariaDB through
 * the dedicated driver. The config keeps a single section so server admins
 * don't have to duplicate connection details.
 */
public final class MariaDBProvider implements DatabaseProvider {

    private final xMystery plugin;

    public MariaDBProvider(xMystery plugin) {
        this.plugin = plugin;
    }

    @Override
    public HikariDataSource createDataSource() {
        FileConfiguration cfg = plugin.config().config();
        String host = cfg.getString("database.mysql.host", "localhost");
        int port    = cfg.getInt("database.mysql.port", 3306);
        String db   = cfg.getString("database.mysql.database", "xMystery");
        String user = cfg.getString("database.mysql.username", "root");
        String pwd  = MySQLProvider.resolvePassword(cfg);

        HikariConfig hc = new HikariConfig();
        hc.setPoolName("xMystery-MariaDB");
        hc.setJdbcUrl("jdbc:mariadb://" + host + ":" + port + "/" + db
                + "?useSSL=false&useUnicode=true&characterEncoding=utf8");
        hc.setUsername(user);
        hc.setPassword(pwd);
        hc.setMaximumPoolSize(cfg.getInt("database.mysql.pool.maximum-pool-size", 10));
        hc.setMinimumIdle(cfg.getInt("database.mysql.pool.minimum-idle", 2));
        hc.setConnectionTimeout(cfg.getLong("database.mysql.pool.connection-timeout", 30_000L));
        hc.setIdleTimeout(cfg.getLong("database.mysql.pool.idle-timeout", 600_000L));
        hc.setMaxLifetime(cfg.getLong("database.mysql.pool.max-lifetime", 1_800_000L));
        return new HikariDataSource(hc);
    }
}
