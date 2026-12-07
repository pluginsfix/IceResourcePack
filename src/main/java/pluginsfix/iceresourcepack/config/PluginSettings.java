package pluginsfix.iceresourcepack.config;

import org.bukkit.configuration.file.FileConfiguration;

public record PluginSettings(
        String packFileName,
        long joinDelayTicks,
        int timeoutSeconds,
        boolean kickOnDecline,
        boolean kickOnFail,
        boolean kickOnTimeout,
        boolean httpServerEnabled,
        String bindHost,
        int port,
        String publicHost,
        String publicUrlOverride,
        boolean sendPackToWhitelisted,
        boolean checkBypassPermission
) {
    public static PluginSettings fromConfig(FileConfiguration config) {
        String packFileName = nonBlank(config.getString("pack.file-name"), "pack.zip");
        long joinDelayTicks = Math.max(0L, config.getLong("pack.join-delay-ticks", 10L));
        int timeoutSeconds = Math.max(0, config.getInt("pack.timeout-seconds", 30));
        boolean kickOnDecline = config.getBoolean("pack.kick-on-decline", true);
        boolean kickOnFail = config.getBoolean("pack.kick-on-fail", true);
        boolean kickOnTimeout = config.getBoolean("pack.kick-on-timeout", true);

        boolean httpEnabled = config.getBoolean("http-server.enabled", true);
        String bindHost = nonBlank(config.getString("http-server.bind-host"), "0.0.0.0");
        int port = clampPort(config.getInt("http-server.port", 8085));
        String publicHost = nonBlank(config.getString("http-server.public-host"), "127.0.0.1");
        String publicUrlOverride = trimOrEmpty(config.getString("http-server.public-url-override"));

        boolean sendToWhitelisted = config.getBoolean("whitelist.send-pack-to-whitelisted", false);
        boolean checkBypassPermission = config.getBoolean("whitelist.check-bypass-permission", false);

        return new PluginSettings(
                packFileName,
                joinDelayTicks,
                timeoutSeconds,
                kickOnDecline,
                kickOnFail,
                kickOnTimeout,
                httpEnabled,
                bindHost,
                port,
                publicHost,
                publicUrlOverride,
                sendToWhitelisted,
                checkBypassPermission
        );
    }

    public String buildPackUrl(String sha1Hex) {
        if (!publicUrlOverride.isEmpty()) {
            return publicUrlOverride;
        }
        return "http://" + publicHost + ":" + port + "/pack/" + sha1Hex + ".zip";
    }

    private static String nonBlank(String value, String fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        return value.trim();
    }

    private static String trimOrEmpty(String value) {
        return value == null ? "" : value.trim();
    }

    private static int clampPort(int port) {
        if (port < 1 || port > 65535) {
            return 8085;
        }
        return port;
    }
}
