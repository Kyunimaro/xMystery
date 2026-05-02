package com.xmystery.kn.models;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Mutable per-player state tracked by xMystery.
 *
 * Held in memory by ManaManager / DatabaseManager and periodically
 * persisted (see config: database.auto-save-interval).
 */
public final class UserData {

    private final UUID uuid;
    private double mana;
    private final Set<String> unlockedBooks = new HashSet<>();
    private String equippedBookId; // currently selected book (null if none)
    private boolean dirty;          // true when something has changed and needs saving

    public UserData(UUID uuid, double mana, String equippedBookId) {
        this.uuid = uuid;
        this.mana = mana;
        this.equippedBookId = equippedBookId;
    }

    public UUID uuid() {
        return uuid;
    }

    public double mana() {
        return mana;
    }

    public void setMana(double mana) {
        if (this.mana != mana) {
            this.mana = mana;
            this.dirty = true;
        }
    }

    public Set<String> unlockedBooks() {
        return unlockedBooks;
    }

    public boolean unlock(String bookId) {
        boolean changed = unlockedBooks.add(bookId);
        if (changed) dirty = true;
        return changed;
    }

    public String equippedBookId() {
        return equippedBookId;
    }

    public void setEquippedBookId(String equippedBookId) {
        if ((this.equippedBookId == null && equippedBookId != null)
                || (this.equippedBookId != null && !this.equippedBookId.equals(equippedBookId))) {
            this.equippedBookId = equippedBookId;
            this.dirty = true;
        }
    }

    public boolean isDirty() {
        return dirty;
    }

    public void clearDirty() {
        this.dirty = false;
    }
}
