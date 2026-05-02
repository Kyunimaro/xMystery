package com.xmystery.kn.database;

import com.xmystery.kn.xMystery;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.configuration.file.FileConfiguration;

public final class MySQLProvider implements DatabaseProvider {

    private final xMystery plugin;

    public MySQLProvider(xMystery plugin) {
        this.plugin = plugin;
    }

    @Override
    public HikariDataSource createDataSource() {
        FileConfiguration cfg = plugin.config().config();
        String host = cfg.getString("database.mysql.host", "localhost");
        int port    = cfg.getInt("database.mysql.port", 3306);
        String db   = cfg.getString("database.mysql.database", "xMystery");
        String user = cfg.getString("database.mysql.username", "root");
        String pwd  = resolvePassword(cfg);

        HikariConfig hc = new HikariConfig();
        hc.setPoolName("xMystery-MySQL");
        hc.setJdbcUrl("jdbc:mysql://" + host + ":" + port + "/" + db
                + "?useSSL=false&allowPublicKeyRetrieval=true&useUnicode=true&characterEncoding=utf8");
        hc.setUsername(user);
        hc.setPassword(pwd);
        hc.setMaximumPoolSize(cfg.getInt("database.mysql.pool.maximum-pool-size", 10));
        hc.setMinimumIdle(cfg.getInt("database.mysql.pool.minimum-idle", 2));
        hc.setConnectionTimeout(cfg.getLong("database.mysql.pool.connection-timeout", 30_000L));
        hc.setIdleTimeout(cfg.getLong("database.mysql.pool.idle-timeout", 600_000L));
        hc.setMaxLifetime(cfg.getLong("database.mysql.pool.max-lifetime", 1_800_000L));
        hc.addDataSourceProperty("cachePrepStmts", "true");
        hc.addDataSourceProperty("prepStmtCacheSize", "250");
        hc.addDataSourceProperty("prepStmtCacheSqlLimit", "2048");
        return new HikariDataSource(hc);
    }

    static String resolvePassword(FileConfiguration cfg) {
        String pwd = cfg.getString("database.mysql.password", "");
        if (pwd == null || pwd.isEmpty()) {
            String env = System.getenv("XMYSTERY_DB_PASSWORD");
            if (env != null) return env;
            return "";
        }
        return pwd;
    }
}
