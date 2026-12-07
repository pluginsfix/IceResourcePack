package pluginsfix.iceresourcepack.command;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.NotNull;
import pluginsfix.iceresourcepack.PackDelivery;
import pluginsfix.iceresourcepack.config.PluginSettings;
import pluginsfix.iceresourcepack.config.WhitelistRegistry;
import pluginsfix.iceresourcepack.domain.PackPolicy;
import pluginsfix.iceresourcepack.domain.PackSnapshot;
import pluginsfix.iceresourcepack.text.Messages;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public final class ResourcePackCommand implements CommandExecutor, TabCompleter {
    private static final String ADMIN_PERMISSION = "iceresourcepack.admin";

    private final Plugin plugin;
    private final PackDelivery delivery;
    private final WhitelistRegistry whitelist;
    private final Messages messages;
    private final Runnable reloadAction;

    public ResourcePackCommand(
            Plugin plugin,
            PackDelivery delivery,
            WhitelistRegistry whitelist,
            Messages messages,
            Runnable reloadAction
    ) {
        this.plugin = plugin;
        this.delivery = delivery;
        this.whitelist = whitelist;
        this.messages = messages;
        this.reloadAction = reloadAction;
    }

    @Override
    public boolean onCommand(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String label,
            @NotNull String[] args
    ) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            messages.send(sender, "no-permission");
            return true;
        }

        if (args.length == 0) {
            messages.send(sender, "help");
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> handleReload(sender);
            case "status" -> handleStatus(sender);
            case "send" -> handleSend(sender, args);
            case "whitelist" -> handleWhitelist(sender, args);
            default -> messages.send(sender, "help");
        }
        return true;
    }

    private void handleReload(CommandSender sender) {
        reloadAction.run();
        messages.send(sender, "reloaded");
    }

    private void handleStatus(CommandSender sender) {
        PluginSettings settings = delivery.currentSettings();
        Optional<PackSnapshot> snapshotOpt = delivery.currentSnapshot();

        String statusText;
        String hash;
        String url;
        if (snapshotOpt.isPresent()) {
            PackSnapshot snapshot = snapshotOpt.get();
            statusText = messages.getRaw("status-ready", Map.of("size", String.valueOf(snapshot.sizeKilobytes())));
            hash = snapshot.sha1Hex();
            url = settings.buildPackUrl(snapshot.sha1Hex());
        } else {
            statusText = messages.getRaw("status-missing", Map.of());
            hash = "-";
            url = "-";
        }

        messages.send(sender, "status-report", Map.of(
                "file", settings.packFileName(),
                "status", statusText,
                "hash", hash,
                "url", url,
                "count", String.valueOf(whitelist.size())
        ));
    }

    private void handleSend(CommandSender sender, String[] args) {
        if (args.length < 2) {
            messages.send(sender, "help");
            return;
        }
        if (delivery.currentSnapshot().isEmpty()) {
            messages.send(sender, "pack-unavailable", Map.of("file", delivery.currentSettings().packFileName()));
            return;
        }

        String targetArg = args[1];
        if ("all".equalsIgnoreCase(targetArg)) {
            int count = 0;
            for (Player online : Bukkit.getOnlinePlayers()) {
                boolean required = !delivery.isExempt(online);
                online.getScheduler().run(
                        plugin,
                        task -> delivery.sendPack(online, required),
                        null
                );
                count++;
            }
            messages.send(sender, "pack-sent-all", Map.of("count", String.valueOf(count)));
            return;
        }

        Player target = Bukkit.getPlayerExact(targetArg);
        if (target == null) {
            messages.send(sender, "player-not-found", Map.of("target", targetArg));
            return;
        }

        boolean required = !delivery.isExempt(target);
        target.getScheduler().run(
                plugin,
                task -> delivery.sendPack(target, required),
                null
        );
        messages.send(sender, "pack-sent", Map.of("target", target.getName()));
    }

    private void handleWhitelist(CommandSender sender, String[] args) {
        if (args.length < 2) {
            messages.send(sender, "help");
            return;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        switch (action) {
            case "list" -> {
                List<String> players = whitelist.listDisplayNames();
                messages.send(sender, "whitelist-header", Map.of("count", String.valueOf(players.size())));
                if (players.isEmpty()) {
                    messages.send(sender, "whitelist-empty");
                } else {
                    for (String name : players) {
                        messages.send(sender, "whitelist-entry", Map.of("target", name));
                    }
                }
                messages.send(sender, "whitelist-footer");
            }
            case "add" -> {
                if (args.length < 3) {
                    messages.send(sender, "help");
                    return;
                }
                String targetName = args[2];
                if (!PackPolicy.isValidPlayerName(targetName)) {
                    messages.send(sender, "whitelist-invalid-name", Map.of("target", targetName));
                    return;
                }
                if (whitelist.add(targetName)) {
                    messages.send(sender, "whitelist-added", Map.of("target", targetName));
                } else {
                    messages.send(sender, "whitelist-already-exists", Map.of("target", targetName));
                }
            }
            case "remove" -> {
                if (args.length < 3) {
                    messages.send(sender, "help");
                    return;
                }
                String targetName = args[2];
                if (whitelist.remove(targetName)) {
                    messages.send(sender, "whitelist-removed", Map.of("target", targetName));
                } else {
                    messages.send(sender, "whitelist-not-found", Map.of("target", targetName));
                }
            }
            default -> messages.send(sender, "help");
        }
    }

    @Override
    public List<String> onTabComplete(
            @NotNull CommandSender sender,
            @NotNull Command command,
            @NotNull String alias,
            @NotNull String[] args
    ) {
        if (!sender.hasPermission(ADMIN_PERMISSION)) {
            return Collections.emptyList();
        }
        if (args.length == 1) {
            return filterPrefix(List.of("status", "reload", "send", "whitelist"), args[0]);
        }
        if (args.length == 2) {
            if ("whitelist".equalsIgnoreCase(args[0])) {
                return filterPrefix(List.of("list", "add", "remove"), args[1]);
            }
            if ("send".equalsIgnoreCase(args[0])) {
                List<String> options = new ArrayList<>();
                options.add("all");
                for (Player online : Bukkit.getOnlinePlayers()) {
                    options.add(online.getName());
                }
                return filterPrefix(options, args[1]);
            }
        }
        if (args.length == 3 && "whitelist".equalsIgnoreCase(args[0])) {
            if ("remove".equalsIgnoreCase(args[1])) {
                return filterPrefix(whitelist.listDisplayNames(), args[2]);
            }
            if ("add".equalsIgnoreCase(args[1])) {
                List<String> names = new ArrayList<>();
                for (Player online : Bukkit.getOnlinePlayers()) {
                    names.add(online.getName());
                }
                return filterPrefix(names, args[2]);
            }
        }
        return Collections.emptyList();
    }

    private static List<String> filterPrefix(List<String> candidates, String prefix) {
        String lower = prefix.toLowerCase(Locale.ROOT);
        List<String> matched = new ArrayList<>();
        for (String candidate : candidates) {
            if (candidate.toLowerCase(Locale.ROOT).startsWith(lower)) {
                matched.add(candidate);
            }
        }
        return matched;
    }
}
