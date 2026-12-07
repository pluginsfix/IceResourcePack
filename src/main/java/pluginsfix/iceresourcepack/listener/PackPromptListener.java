package pluginsfix.iceresourcepack.listener;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerResourcePackStatusEvent;
import pluginsfix.iceresourcepack.PackDelivery;

public final class PackPromptListener implements Listener {
    private final PackDelivery delivery;

    public PackPromptListener(PackDelivery delivery) {
        this.delivery = delivery;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerJoin(PlayerJoinEvent event) {
        delivery.handleJoin(event.getPlayer());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onResourcePackStatus(PlayerResourcePackStatusEvent event) {
        delivery.handleStatus(event.getPlayer(), event.getID(), event.getStatus());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onPlayerQuit(PlayerQuitEvent event) {
        delivery.handleQuit(event.getPlayer().getUniqueId());
    }
}
