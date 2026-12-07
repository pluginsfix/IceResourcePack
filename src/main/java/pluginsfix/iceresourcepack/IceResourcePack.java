package pluginsfix.iceresourcepack;

import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;
import pluginsfix.iceresourcepack.command.ResourcePackCommand;
import pluginsfix.iceresourcepack.config.PluginSettings;
import pluginsfix.iceresourcepack.config.WhitelistRegistry;
import pluginsfix.iceresourcepack.http.PackHttpServer;
import pluginsfix.iceresourcepack.listener.PackPromptListener;
import pluginsfix.iceresourcepack.text.Messages;

public final class IceResourcePack extends JavaPlugin {
    private Messages messages;
    private WhitelistRegistry whitelist;
    private PackHttpServer httpServer;
    private PackDelivery delivery;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.messages = new Messages(this);
        this.messages.reload();

        this.whitelist = new WhitelistRegistry(this);
        this.whitelist.reloadFromConfig();

        PluginSettings settings = PluginSettings.fromConfig(getConfig());
        this.httpServer = new PackHttpServer(getLogger());
        this.delivery = new PackDelivery(this, settings, messages, whitelist, httpServer);
        this.delivery.reloadSettingsAndHttp(settings);

        getServer().getPluginManager().registerEvents(new PackPromptListener(delivery), this);

        PluginCommand command = getCommand("iceresourcepack");
        if (command != null) {
            ResourcePackCommand executor = new ResourcePackCommand(this, delivery, whitelist, messages, this::reloadPlugin);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }
    }

    @Override
    public void onDisable() {
        if (httpServer != null) {
            httpServer.stop();
        }
    }

    private void reloadPlugin() {
        reloadConfig();
        messages.reload();
        whitelist.reloadFromConfig();
        PluginSettings updated = PluginSettings.fromConfig(getConfig());
        delivery.reloadSettingsAndHttp(updated);
    }
}
