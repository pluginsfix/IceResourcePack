package pluginsfix.iceresourcepack.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

final class PackPolicyTest {
    @Test
    void whitelistedPlayerIsExemptRegardlessOfPermission() {
        assertThat(PackPolicy.isExempt(true, false, false)).isTrue();
        assertThat(PackPolicy.isExempt(true, false, true)).isTrue();
    }

    @Test
    void bypassPermissionAppliesOnlyWhenEnabled() {
        assertThat(PackPolicy.isExempt(false, true, false)).isFalse();
        assertThat(PackPolicy.isExempt(false, true, true)).isTrue();
    }

    @Test
    void nonExemptPlayerIsKickedOnDeclineOrDiscardWhenConfigured() {
        assertThat(PackPolicy.evaluateResponse(PackClientStatus.DECLINED, false, true, true))
                .isEqualTo(PackResponseOutcome.KICK_DECLINED);
        assertThat(PackPolicy.evaluateResponse(PackClientStatus.DISCARDED, false, true, true))
                .isEqualTo(PackResponseOutcome.KICK_DECLINED);
    }

    @Test
    void exemptPlayerIsNeverKickedEvenWhenDecliningOrFailing() {
        assertThat(PackPolicy.evaluateResponse(PackClientStatus.DECLINED, true, true, true))
                .isEqualTo(PackResponseOutcome.IGNORE);
        assertThat(PackPolicy.evaluateResponse(PackClientStatus.FAILED_DOWNLOAD, true, true, true))
                .isEqualTo(PackResponseOutcome.IGNORE);
        assertThat(PackPolicy.shouldKickOnTimeout(true, true, false)).isFalse();
    }

    @Test
    void nonExemptPlayerIsKickedOnDownloadFailureWhenConfigured() {
        assertThat(PackPolicy.evaluateResponse(PackClientStatus.FAILED_DOWNLOAD, false, true, true))
                .isEqualTo(PackResponseOutcome.KICK_FAILED);
        assertThat(PackPolicy.evaluateResponse(PackClientStatus.INVALID_URL, false, true, true))
                .isEqualTo(PackResponseOutcome.KICK_FAILED);
        assertThat(PackPolicy.evaluateResponse(PackClientStatus.FAILED_RELOAD, false, true, true))
                .isEqualTo(PackResponseOutcome.KICK_FAILED);
    }

    @Test
    void timeoutDoesNotKickPlayerWhoAlreadyAcceptedDownload() {
        assertThat(PackPolicy.shouldKickOnTimeout(false, true, true)).isFalse();
        assertThat(PackPolicy.shouldKickOnTimeout(false, true, false)).isTrue();
    }

    @Test
    void playerNameValidationRejectsInvalidCharactersAndLengths() {
        assertThat(PackPolicy.isValidPlayerName("Notch")).isTrue();
        assertThat(PackPolicy.isValidPlayerName(".Bedrock_User1")).isTrue();
        assertThat(PackPolicy.isValidPlayerName("a")).isFalse();
        assertThat(PackPolicy.isValidPlayerName("bad name")).isFalse();
        assertThat(PackPolicy.isValidPlayerName("../hack")).isFalse();
        assertThat(PackPolicy.isValidPlayerName(null)).isFalse();
    }
}
