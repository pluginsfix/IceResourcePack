package pluginsfix.iceresourcepack;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import org.bukkit.plugin.java.JavaPlugin;
import pluginsfix.iceresourcepack.config.PluginSettings;
import pluginsfix.iceresourcepack.config.WhitelistRegistry;
import pluginsfix.iceresourcepack.domain.PackArchiveReader;
import pluginsfix.iceresourcepack.domain.PackClientStatus;
import pluginsfix.iceresourcepack.domain.PackPolicy;
import pluginsfix.iceresourcepack.domain.PackResponseOutcome;
import pluginsfix.iceresourcepack.domain.PackSnapshot;
import pluginsfix.iceresourcepack.http.PackHttpServer;
import pluginsfix.iceresourcepack.text.Messages;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PackDelivery {
    private static final String BYPASS_PERMISSION = "iceresourcepack.bypass";

    private record PendingPackState(UUID packId, boolean accepted) {
    }

    private final JavaPlugin plugin;
    private final Messages messages;
    private final WhitelistRegistry whitelist;
    private final PackHttpServer httpServer;
    private final Map<UUID, PendingPackState> pendingStates = new ConcurrentHashMap<>();

    private volatile PluginSettings settings;

    public PackDelivery(
            JavaPlugin plugin,
            PluginSettings settings,
            Messages messages,
            WhitelistRegistry whitelist,
            PackHttpServer httpServer
    ) {
        this.plugin = plugin;
        this.settings = settings;
        this.messages = messages;
        this.whitelist = whitelist;
        this.httpServer = httpServer;
    }

    public void reloadSettingsAndHttp(PluginSettings newSettings) {
        this.settings = newSettings;
        try {
            httpServer.configure(newSettings.httpServerEnabled(), newSettings.bindHost(), newSettings.port());
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to start HTTP server on " + newSettings.bindHost() + ":" + newSettings.port() + " - " + e.getMessage());
        }
        Bukkit.getAsyncScheduler().runNow(plugin, task -> loadPackArchive(newSettings));
    }

    public void loadPackArchive(PluginSettings activeSettings) {
        Path dataDir = plugin.getDataFolder().toPath();
        try {
            Optional<PackSnapshot> loaded = PackArchiveReader.read(dataDir, activeSettings.packFileName());
            if (loaded.isEmpty()) {
                httpServer.updateSnapshot(null);
                plugin.getLogger().warning("Resource pack file not found: " + dataDir.resolve(activeSettings.packFileName()));
                return;
            }
            PackSnapshot snapshot = loaded.get();
            httpServer.updateSnapshot(snapshot);
            plugin.getLogger().info("Loaded resource pack file=" + snapshot.fileName() + " size=" + snapshot.sizeKilobytes() + "KB sha1=" + snapshot.sha1Hex());
        } catch (IOException | IllegalArgumentException | SecurityException e) {
            httpServer.updateSnapshot(null);
            plugin.getLogger().severe("Failed to load resource pack " + activeSettings.packFileName() + ": " + e.getMessage());
        }
    }

    public void handleJoin(Player player) {
        PluginSettings active = this.settings;
        boolean exempt = isExempt(player, active);
        if (!PackPolicy.shouldSendOnJoin(exempt, active.sendPackToWhitelisted())) {
            return;
        }
        boolean required = !exempt;
        long delayTicks = Math.max(1L, active.joinDelayTicks());
        player.getScheduler().runDelayed(plugin, task -> sendPack(player, required), null, delayTicks);
    }

    public boolean sendPack(Player player, boolean required) {
        if (!player.isOnline()) {
            return false;
        }
        Optional<PackSnapshot> snapshotOpt = httpServer.currentSnapshot();
        if (snapshotOpt.isEmpty()) {
            return false;
        }
        PluginSettings active = this.settings;
        if (!hasDeliveryEndpoint(active)) {
            plugin.getLogger().warning("Cannot send resource pack: HTTP server is not running and public-url-override is empty");
            return false;
        }
        PackSnapshot snapshot = snapshotOpt.get();
        String url = active.buildPackUrl(snapshot.sha1Hex());
        Component prompt = messages.getComponent("pack-prompt");

        pendingStates.put(player.getUniqueId(), new PendingPackState(snapshot.id(), false));
        player.setResourcePack(snapshot.id(), url, snapshot.sha1Bytes(), prompt, required);

        if (required && active.timeoutSeconds() > 0) {
            long timeoutTicks = active.timeoutSeconds() * 20L;
            player.getScheduler().runDelayed(plugin, task -> handleTimeout(player, snapshot.id()), null, timeoutTicks);
        }
        return true;
    }

    private boolean hasDeliveryEndpoint(PluginSettings active) {
        return !active.publicUrlOverride().isEmpty() || httpServer.isRunning();
    }

    public void handleStatus(Player player, UUID packId, PlayerResourcePackStatusEvent.Status status) {
        Optional<PackSnapshot> snapshotOpt = httpServer.currentSnapshot();
        if (snapshotOpt.isEmpty() || !snapshotOpt.get().id().equals(packId)) {
            return;
        }

        PluginSettings active = this.settings;
        boolean exempt = isExempt(player, active);
        PackClientStatus domainStatus = mapStatus(status);
        PackResponseOutcome outcome = PackPolicy.evaluateResponse(
                domainStatus,
                exempt,
                active.kickOnDecline(),
                active.kickOnFail()
        );

        UUID playerUuid = player.getUniqueId();
        switch (outcome) {
            case ACCEPTED_DOWNLOADING -> pendingStates.computeIfPresent(
                    playerUuid,
                    (id, current) -> current.packId().equals(packId)
                            ? new PendingPackState(packId, true)
                            : current
            );
            case LOADED -> {
                pendingStates.remove(playerUuid);
                messages.send(player, "pack-loaded");
            }
            case KICK_DECLINED -> {
                pendingStates.remove(playerUuid);
                player.kick(messages.getComponent("kick-declined"));
            }
            case KICK_FAILED -> {
                pendingStates.remove(playerUuid);
                player.kick(messages.getComponent("kick-failed"));
            }
            case IGNORE -> {
                if (domainStatus != PackClientStatus.ACCEPTED && domainStatus != PackClientStatus.DOWNLOADED) {
                    pendingStates.remove(playerUuid);
                }
            }
        }
    }

    public void handleQuit(UUID playerUuid) {
        pendingStates.remove(playerUuid);
    }

    public PluginSettings currentSettings() {
        return settings;
    }

    public Optional<PackSnapshot> currentSnapshot() {
        return httpServer.currentSnapshot();
    }

    public boolean isExempt(Player player) {
        return isExempt(player, this.settings);
    }

    private boolean isExempt(Player player, PluginSettings active) {
        return PackPolicy.isExempt(
                whitelist.isWhitelisted(player.getName()),
                player.hasPermission(BYPASS_PERMISSION),
                active.checkBypassPermission()
        );
    }

    private void handleTimeout(Player player, UUID expectedPackId) {
        if (!player.isOnline()) {
            pendingStates.remove(player.getUniqueId());
            return;
        }
        PendingPackState state = pendingStates.get(player.getUniqueId());
        if (state == null || !state.packId().equals(expectedPackId)) {
            return;
        }
        PluginSettings active = this.settings;
        boolean exempt = isExempt(player, active);
        if (PackPolicy.shouldKickOnTimeout(exempt, active.kickOnTimeout(), state.accepted())) {
            pendingStates.remove(player.getUniqueId());
            player.kick(messages.getComponent("kick-timeout"));
        }
    }

    private static PackClientStatus mapStatus(PlayerResourcePackStatusEvent.Status status) {
        return switch (status) {
            case ACCEPTED -> PackClientStatus.ACCEPTED;
            case DOWNLOADED -> PackClientStatus.DOWNLOADED;
            case SUCCESSFULLY_LOADED -> PackClientStatus.SUCCESSFULLY_LOADED;
            case DECLINED -> PackClientStatus.DECLINED;
            case DISCARDED -> PackClientStatus.DISCARDED;
            case FAILED_DOWNLOAD -> PackClientStatus.FAILED_DOWNLOAD;
            case INVALID_URL -> PackClientStatus.INVALID_URL;
            case FAILED_RELOAD -> PackClientStatus.FAILED_RELOAD;
        };
    }
}
