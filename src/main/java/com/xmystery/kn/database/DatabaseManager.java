package com.xmystery.kn.database;

import com.xmystery.kn.models.UserData;
import com.xmystery.kn.xMystery;
import com.zaxxer.hikari.HikariDataSource;
import org.bukkit.Bukkit;
import org.bukkit.scheduler.BukkitTask;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Owns the HikariCP DataSource and provides async load / save helpers.
 *
 * Schema:
 *   xmystery_users(uuid PK, mana, equipped_book)
 *   xmystery_unlocks(uuid, book_id, PRIMARY KEY(uuid, book_id))
 *
 * All blocking JDBC happens on the Bukkit async scheduler.
 */
public final class DatabaseManager {

    private final xMystery plugin;
    private HikariDataSource ds;
    private BukkitTask autoSaveTask;

    public DatabaseManager(xMystery plugin) {
        this.plugin = plugin;
    }

    public void init() {
        if (!plugin.config().databaseEnabled()) {
            // Default to local SQLite even if "enabled: false" — plugin still needs persistence.
            this.ds = new SQLiteProvider(plugin).createDataSource();
        } else {
            String type = plugin.config().databaseType();
            DatabaseProvider provider = switch (type.toLowerCase(Locale.ROOT)) {
                case "mysql"   -> new MySQLProvider(plugin);
                case "mariadb" -> new MariaDBProvider(plugin);
                default        -> new SQLiteProvider(plugin);
            };
            this.ds = provider.createDataSource();
        }

        try (Connection c = ds.getConnection(); var st = c.createStatement()) {
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS xmystery_users (
                        uuid VARCHAR(36) PRIMARY KEY,
                        mana DOUBLE NOT NULL,
                        equipped_book VARCHAR(64)
                    )""");
            st.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS xmystery_unlocks (
                        uuid VARCHAR(36) NOT NULL,
                        book_id VARCHAR(64) NOT NULL,
                        PRIMARY KEY (uuid, book_id)
                    )""");
        } catch (SQLException e) {
            plugin.getLogger().log(Level.SEVERE, "Failed to initialise database schema", e);
        }

        // Scheduled bulk save for online players
        long periodTicks = Math.max(1, plugin.config().autoSaveInterval()) * 20L;
        this.autoSaveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(
                plugin, this::saveAllOnline, periodTicks, periodTicks);
    }

    public void shutdown() {
        if (autoSaveTask != null) autoSaveTask.cancel();
        // Final save (synchronous on shutdown is fine — server is going down anyway)
        saveAllOnlineSync();
        if (ds != null) ds.close();
    }

    // ── Async helpers ───────────────────────────────────────────────

    public void loadAsync(UUID uuid, java.util.function.Consumer<UserData> callback) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> {
            UserData ud = loadSync(uuid);
            Bukkit.getScheduler().runTask(plugin, () -> callback.accept(ud));
        });
    }

    public void saveAsync(UserData ud) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> saveSync(ud));
    }

    public void saveAllOnline() {
        for (UserData ud : plugin.mana().all().values()) {
            if (ud.isDirty()) saveSync(ud);
        }
    }

    public void saveAllOnlineSync() {
        for (UserData ud : plugin.mana().all().values()) {
            saveSync(ud);
        }
    }

    /** Async DELETE of a user's data. */
    public void resetAsync(UUID uuid) {
        Bukkit.getScheduler().runTaskAsynchronously(plugin, () -> resetSync(uuid));
    }

    // ── Sync (off-thread) implementations ───────────────────────────

    public UserData loadSync(UUID uuid) {
        UserData ud = new UserData(uuid, plugin.config().manaMax(), null);
        try (Connection c = ds.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT mana, equipped_book FROM xmystery_users WHERE uuid = ?")) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) {
                        ud = new UserData(uuid, rs.getDouble("mana"), rs.getString("equipped_book"));
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT book_id FROM xmystery_unlocks WHERE uuid = ?")) {
                ps.setString(1, uuid.toString());
                try (ResultSet rs = ps.executeQuery()) {
                    Set<String> ids = new HashSet<>();
                    while (rs.next()) ids.add(rs.getString(1));
                    ud.unlockedBooks().addAll(ids);
                }
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to load user " + uuid, e);
        }
        ud.clearDirty();
        return ud;
    }

    public void saveSync(UserData ud) {
        try (Connection c = ds.getConnection()) {
            // upsert user row (works on SQLite, MySQL 8+, MariaDB 10.3+)
            String upsert = """
                    INSERT INTO xmystery_users(uuid, mana, equipped_book)
                    VALUES(?,?,?)
                    ON CONFLICT(uuid) DO UPDATE SET
                        mana = excluded.mana,
                        equipped_book = excluded.equipped_book""";
            try (PreparedStatement ps = c.prepareStatement(upsert)) {
                ps.setString(1, ud.uuid().toString());
                ps.setDouble(2, ud.mana());
                ps.setString(3, ud.equippedBookId());
                ps.executeUpdate();
            } catch (SQLException ignored) {
                // MySQL ≤5.7 doesn't speak ON CONFLICT; fall back to MERGE-via-REPLACE
                try (PreparedStatement ps = c.prepareStatement(
                        "REPLACE INTO xmystery_users(uuid, mana, equipped_book) VALUES(?,?,?)")) {
                    ps.setString(1, ud.uuid().toString());
                    ps.setDouble(2, ud.mana());
                    ps.setString(3, ud.equippedBookId());
                    ps.executeUpdate();
                }
            }
            // unlocked books: delete + reinsert (small N)
            try (PreparedStatement del = c.prepareStatement(
                    "DELETE FROM xmystery_unlocks WHERE uuid = ?")) {
                del.setString(1, ud.uuid().toString());
                del.executeUpdate();
            }
            if (!ud.unlockedBooks().isEmpty()) {
                try (PreparedStatement ins = c.prepareStatement(
                        "INSERT INTO xmystery_unlocks(uuid, book_id) VALUES(?,?)")) {
                    for (String id : ud.unlockedBooks()) {
                        ins.setString(1, ud.uuid().toString());
                        ins.setString(2, id);
                        ins.addBatch();
                    }
                    ins.executeBatch();
                }
            }
            ud.clearDirty();
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to save user " + ud.uuid(), e);
        }
    }

    public void resetSync(UUID uuid) {
        try (Connection c = ds.getConnection()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM xmystery_users WHERE uuid = ?")) {
                ps.setString(1, uuid.toString());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "DELETE FROM xmystery_unlocks WHERE uuid = ?")) {
                ps.setString(1, uuid.toString());
                ps.executeUpdate();
            }
        } catch (SQLException e) {
            plugin.getLogger().log(Level.WARNING, "Failed to reset user " + uuid, e);
        }
    }

    public HikariDataSource dataSource() {
        return ds;
    }
}
