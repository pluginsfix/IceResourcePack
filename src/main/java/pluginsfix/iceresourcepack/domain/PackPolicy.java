package pluginsfix.iceresourcepack.domain;

import java.util.Locale;
import java.util.regex.Pattern;

public final class PackPolicy {
    private static final Pattern VALID_PLAYER_NAME = Pattern.compile("^[a-zA-Z0-9_.]{2,24}$");

    private PackPolicy() {
    }

    public static boolean isExempt(boolean whitelisted, boolean hasBypassPermission, boolean checkBypassPermission) {
        return whitelisted || (checkBypassPermission && hasBypassPermission);
    }

    public static boolean shouldSendOnJoin(boolean exempt, boolean sendToWhitelisted) {
        return !exempt || sendToWhitelisted;
    }

    public static PackResponseOutcome evaluateResponse(
            PackClientStatus status,
            boolean exempt,
            boolean kickOnDecline,
            boolean kickOnFail
    ) {
        return switch (status) {
            case ACCEPTED, DOWNLOADED -> PackResponseOutcome.ACCEPTED_DOWNLOADING;
            case SUCCESSFULLY_LOADED -> PackResponseOutcome.LOADED;
            case DECLINED, DISCARDED -> (exempt || !kickOnDecline)
                    ? PackResponseOutcome.IGNORE
                    : PackResponseOutcome.KICK_DECLINED;
            case FAILED_DOWNLOAD, INVALID_URL, FAILED_RELOAD -> (exempt || !kickOnFail)
                    ? PackResponseOutcome.IGNORE
                    : PackResponseOutcome.KICK_FAILED;
        };
    }

    public static boolean shouldKickOnTimeout(boolean exempt, boolean kickOnTimeout, boolean alreadyAccepted) {
        return !exempt && kickOnTimeout && !alreadyAccepted;
    }

    public static String normalizeName(String name) {
        if (name == null) {
            return "";
        }
        return name.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean isValidPlayerName(String name) {
        return name != null && VALID_PLAYER_NAME.matcher(name.trim()).matches();
    }
}
