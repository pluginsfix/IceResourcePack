package pluginsfix.iceresourcepack.text;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class Messages {
    private static final String PREFIX_MESSAGE = "[message] ";
    private static final String PREFIX_ACTIONBAR = "[actionbar] ";
    private static final String PREFIX_SOUND = "[sound] ";

    private static final LegacyComponentSerializer SERIALIZER = LegacyComponentSerializer.builder()
            .character('&')
            .hexCharacter('#')
            .hexColors()
            .build();

    private final JavaPlugin plugin;
    private final Path messagesPath;
    private final Map<String, List<String>> listEntries = new ConcurrentHashMap<>();
    private final Map<String, String> singleEntries = new ConcurrentHashMap<>();

    public Messages(JavaPlugin plugin) {
        this.plugin = plugin;
        this.messagesPath = plugin.getDataFolder().toPath().resolve("messages.yml");
    }

    public void reload() {
        if (!Files.exists(messagesPath)) {
            plugin.saveResource("messages.yml", false);
        }
        YamlConfiguration yaml;
        try {
            yaml = YamlConfiguration.loadConfiguration(Files.newBufferedReader(messagesPath));
        } catch (IOException e) {
            plugin.getLogger().severe("Failed to load messages.yml: " + e.getMessage());
            return;
        }

        listEntries.clear();
        singleEntries.clear();

        for (String key : yaml.getKeys(true)) {
            if (yaml.isList(key)) {
                listEntries.put(key, List.copyOf(yaml.getStringList(key)));
            } else if (yaml.isString(key)) {
                String value = yaml.getString(key);
                if (value != null) {
                    singleEntries.put(key, value);
                }
            }
        }
    }

    public void send(CommandSender sender, String key) {
        send(sender, key, Map.of());
    }

    public void send(CommandSender sender, String key, Map<String, String> placeholders) {
        List<String> lines = listEntries.get(key);
        if (lines == null) {
            String single = singleEntries.get(key);
            if (single == null) {
                plugin.getLogger().warning("Missing message key in messages.yml: " + key);
                return;
            }
            lines = List.of(single);
        }

        for (String rawLine : lines) {
            String line = applyPlaceholders(rawLine, placeholders);
            if (line.startsWith(PREFIX_SOUND)) {
                if (sender instanceof Player player) {
                    playSound(player, line.substring(PREFIX_SOUND.length()).trim());
                }
                continue;
            }
            if (line.startsWith(PREFIX_ACTIONBAR)) {
                if (sender instanceof Player player) {
                    player.sendActionBar(deserialize(line.substring(PREFIX_ACTIONBAR.length())));
                }
                continue;
            }
            if (line.startsWith(PREFIX_MESSAGE)) {
                sender.sendMessage(deserialize(line.substring(PREFIX_MESSAGE.length())));
                continue;
            }
            sender.sendMessage(deserialize(line));
        }
    }

    public Component getComponent(String key) {
        return getComponent(key, Map.of());
    }

    public Component getComponent(String key, Map<String, String> placeholders) {
        List<String> lines = listEntries.get(key);
        if (lines != null && !lines.isEmpty()) {
            Component combined = Component.empty();
            for (int i = 0; i < lines.size(); i++) {
                if (i > 0) {
                    combined = combined.append(Component.newline());
                }
                combined = combined.append(deserialize(applyPlaceholders(lines.get(i), placeholders)));
            }
            return combined.decoration(TextDecoration.ITALIC, false);
        }

        String single = singleEntries.get(key);
        if (single == null) {
            plugin.getLogger().warning("Missing message key in messages.yml: " + key);
            return Component.empty();
        }
        return deserialize(applyPlaceholders(single, placeholders));
    }

    public String getRaw(String key, Map<String, String> placeholders) {
        String single = singleEntries.get(key);
        if (single == null) {
            plugin.getLogger().warning("Missing message key in messages.yml: " + key);
            return "";
        }
        return applyPlaceholders(single, placeholders);
    }

    private Component deserialize(String text) {
        return SERIALIZER.deserialize(text).decoration(TextDecoration.ITALIC, false);
    }

    private String applyPlaceholders(String input, Map<String, String> placeholders) {
        if (placeholders.isEmpty()) {
            return input;
        }
        String result = input;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace("{" + entry.getKey() + "}", entry.getValue());
        }
        return result;
    }

    private void playSound(Player player, String soundName) {
        if (soundName.isEmpty()) {
            return;
        }
        try {
            Sound sound = Sound.valueOf(soundName.toUpperCase(Locale.ROOT));
            player.playSound(player.getLocation(), sound, 1.0f, 1.0f);
        } catch (IllegalArgumentException e) {
            plugin.getLogger().warning("Invalid sound in messages.yml: " + soundName);
        }
    }
}
