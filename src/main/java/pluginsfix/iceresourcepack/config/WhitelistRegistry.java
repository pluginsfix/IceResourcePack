package pluginsfix.iceresourcepack.config;

import org.bukkit.plugin.java.JavaPlugin;
import pluginsfix.iceresourcepack.domain.PackPolicy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.ReadWriteLock;
import java.util.concurrent.locks.ReentrantReadWriteLock;

public final class WhitelistRegistry {
    private final JavaPlugin plugin;
    private final ReadWriteLock lock = new ReentrantReadWriteLock();
    private final Map<String, String> entries = new LinkedHashMap<>();

    public WhitelistRegistry(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void reloadFromConfig() {
        List<String> configured = plugin.getConfig().getStringList("whitelist.players");
        lock.writeLock().lock();
        try {
            entries.clear();
            for (String raw : configured) {
                if (raw == null || raw.isBlank()) {
                    continue;
                }
                String trimmed = raw.trim();
                entries.put(PackPolicy.normalizeName(trimmed), trimmed);
            }
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean isWhitelisted(String playerName) {
        String normalized = PackPolicy.normalizeName(playerName);
        if (normalized.isEmpty()) {
            return false;
        }
        lock.readLock().lock();
        try {
            return entries.containsKey(normalized);
        } finally {
            lock.readLock().unlock();
        }
    }

    public boolean add(String playerName) {
        String trimmed = playerName.trim();
        String normalized = PackPolicy.normalizeName(trimmed);
        lock.writeLock().lock();
        try {
            if (entries.containsKey(normalized)) {
                return false;
            }
            entries.put(normalized, trimmed);
            persistLocked();
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public boolean remove(String playerName) {
        String normalized = PackPolicy.normalizeName(playerName);
        lock.writeLock().lock();
        try {
            if (entries.remove(normalized) == null) {
                return false;
            }
            persistLocked();
            return true;
        } finally {
            lock.writeLock().unlock();
        }
    }

    public List<String> listDisplayNames() {
        lock.readLock().lock();
        try {
            return List.copyOf(entries.values());
        } finally {
            lock.readLock().unlock();
        }
    }

    public int size() {
        lock.readLock().lock();
        try {
            return entries.size();
        } finally {
            lock.readLock().unlock();
        }
    }

    private void persistLocked() {
        plugin.getConfig().set("whitelist.players", new ArrayList<>(entries.values()));
        plugin.saveConfig();
    }
}
