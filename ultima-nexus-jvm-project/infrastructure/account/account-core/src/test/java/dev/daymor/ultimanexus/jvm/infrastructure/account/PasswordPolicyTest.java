/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Decision D2: fifteen characters minimum, at least sixty-four allowed, no composition rules, a blocklist and pattern
 * checks, the reason named, the password judged exactly as submitted.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PasswordPolicyTest {

    /** The policy under test, over the bundled list. */
    private static final PasswordPolicy POLICY = PasswordPolicy.withBundledBlocklist();

    /** Fifteen characters, all lower case letters, no pattern (the gate is tested in PasswordGuessabilityTest). */
    private static final String FIFTEEN = "kqzvmwxjhdbpftu";

    /** Fifteen characters with a second kind of character: the minimum, accepted without any composition rule. */
    private static final String FIFTEEN_MIXED = "kqzvmwxjhdbpft7";

    /** Eighteen plain lower case letters. */
    private static final String EIGHTEEN = "kqzvmwxjhdbpfturgn";

    /** A length the policy accepts, in the middle of its range. */
    private static final int MIDDLE = 64;

    /** The longest acceptable password. */
    private static final int MAXIMUM = 200;

    /** The radix of the generated words. */
    private static final int RADIX = 36;

    /** The username the context tests use. */
    private static final String MALCOLM = "malcolm";

    /** The account's own details. */
    private static final List<String> NO_CONTEXT = List.of();

    @Test
    void fifteenCharactersAreAccepted() {

        assertThat(FIFTEEN_MIXED).hasSize(FIFTEEN.length());
        assertThat(POLICY.violations(FIFTEEN_MIXED, NO_CONTEXT)).isEmpty();
    }

    @Test
    void fourteenCharactersAreRejectedWithTheReason() {

        assertThat(POLICY.violations(FIFTEEN.substring(1), NO_CONTEXT))
            .containsExactly(PasswordPolicy.Violation.TOO_SHORT);
        assertThat(PasswordPolicy.Violation.TOO_SHORT.message()).contains("15");
    }

    @Test
    void noCompositionIsDemanded() {

        assertThat(POLICY.accepts("purple giraffe tiger", NO_CONTEXT)).isTrue();
        assertThat(POLICY.accepts("PURPLEGIRAFFETIGER", NO_CONTEXT)).isTrue();
        assertThat(POLICY.accepts("日本語のパスフレーズですよ長い", NO_CONTEXT)).isTrue();
    }

    @Test
    void sixtyFourAndTwoHundredCharactersAreAccepted() {

        assertThat(POLICY.accepts(distinctWords(MIDDLE), NO_CONTEXT)).isTrue();
        assertThat(POLICY.accepts(distinctWords(MAXIMUM), NO_CONTEXT)).isTrue();
    }

    @Test
    void moreThanTwoHundredCharactersAreRejectedNotTruncated() {

        assertThat(POLICY.violations(distinctWords(MAXIMUM + 1), NO_CONTEXT))
            .contains(PasswordPolicy.Violation.TOO_LONG);
    }

    @Test
    void shouldCountCodePointsNotUtf16Units() {

        final String fifteenEmoji = "😀😁😂😃😄😅" + "😆😇😈😉😊😋😌😍" + "😎";

        assertThat(POLICY.violations(fifteenEmoji, NO_CONTEXT)).doesNotContain(PasswordPolicy.Violation.TOO_SHORT);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "password1234567", "Password123456789", "PASSWORD123456789", "iloveyou1234567", "xxqwertyuiopxx1234"
    })
    void blocklistedPasswordsAreRejectedWhateverTheirCase(final String password) {

        assertThat(POLICY.violations(password, NO_CONTEXT)).isNotEmpty();
    }

    @Test
    void shouldRejectPasswordTheCustomBlocklistKnows() {

        final PasswordPolicy strict = new PasswordPolicy(EIGHTEEN::equals);

        assertThat(strict.violations(EIGHTEEN, NO_CONTEXT)).contains(PasswordPolicy.Violation.BLOCKED);
    }

    @Test
    void shouldJudgeThePasswordExactlyAsSubmitted() {

        assertThat(POLICY.accepts(FIFTEEN.substring(1) + " ", NO_CONTEXT))
            .as("a trailing space is a character, not whitespace to trim")
            .isTrue();
        assertThat(POLICY.accepts(" " + FIFTEEN.substring(2), NO_CONTEXT)).isFalse();
    }

    @Test
    void shouldRejectRunsSequencesAndKeyboardWalks() {

        assertThat(POLICY.violations("aaaaaaaaaaaaaaaa", NO_CONTEXT)).contains(PasswordPolicy.Violation.REPEATED);
        assertThat(POLICY.violations("nightnightnightnight", NO_CONTEXT)).contains(PasswordPolicy.Violation.REPEATED);
        assertThat(POLICY.violations("abcdefghijklmnop", NO_CONTEXT)).contains(PasswordPolicy.Violation.PREDICTABLE);
        assertThat(POLICY.violations("qwertyuiopasdfgh", NO_CONTEXT)).contains(PasswordPolicy.Violation.PREDICTABLE);
    }

    @Test
    void shouldRejectPasswordContainingTheUsernameOrTheAddress() {

        assertThat(POLICY.violations("zq-malcolm-vkjw-pt", List.of(MALCOLM, "m@example.org")))
            .containsExactly(PasswordPolicy.Violation.CONTAINS_ACCOUNT_DETAIL);
        assertThat(POLICY.violations("zq-someone-vkjw-pt", List.of(MALCOLM, "someone@example.org")))
            .containsExactly(PasswordPolicy.Violation.CONTAINS_ACCOUNT_DETAIL);
    }

    @Test
    void shouldIgnoreShortUsernameThatWouldRejectHarmlessPasswords() {

        assertThat(POLICY.accepts("zq-bob-vkjw-ptyfhm", List.of("bob"))).isTrue();
    }

    @Test
    void shouldReportEveryBrokenRuleAtOnce() {

        assertThat(POLICY.violations("aaaa", NO_CONTEXT)).contains(PasswordPolicy.Violation.TOO_SHORT,
            PasswordPolicy.Violation.REPEATED);
    }

    private static String distinctWords(final int length) {

        final StringBuilder text = new StringBuilder();
        int index = 0;

        while (text.length() < length) {

            text.append('w').append(Integer.toString(index, RADIX)).append("q ");
            index++;
        }
        return text.substring(0, length);
    }
}
