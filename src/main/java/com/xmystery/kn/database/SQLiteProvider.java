package com.xmystery.kn.database;

import com.xmystery.kn.xMystery;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;

import java.io.File;

public final class SQLiteProvider implements DatabaseProvider {

    private final xMystery plugin;

    public SQLiteProvider(xMystery plugin) {
        this.plugin = plugin;
    }

    @Override
    public HikariDataSource createDataSource() {
        File dataFolder = plugin.getDataFolder();
        if (!dataFolder.exists() && !dataFolder.mkdirs()) {
            plugin.getLogger().warning("Could not create data folder: " + dataFolder);
        }
        String fileName = plugin.config().config().getString("database.sqlite.file", "xmystery.db");
        File dbFile = new File(dataFolder, fileName);

        HikariConfig hc = new HikariConfig();
        hc.setPoolName("xMystery-SQLite");
        hc.setJdbcUrl("jdbc:sqlite:" + dbFile.getAbsolutePath());
        // SQLite is single-writer; keep the pool tiny.
        hc.setMaximumPoolSize(1);
        hc.setMinimumIdle(1);
        hc.setConnectionTestQuery("SELECT 1");
        return new HikariDataSource(hc);
    }
}
