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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The guessability gate of the {@link PasswordPolicy} (NIST SP 800-63B-4, OWASP ASVS 5.0): length and variety, never
 * composition, on by default, configurable and typed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PasswordGuessabilityTest {

    /** The policy under test, over the bundled list and the default gate. */
    private static final PasswordPolicy POLICY = PasswordPolicy.withBundledBlocklist();

    /** Fifteen plain lower case letters, no pattern. */
    private static final String FIFTEEN = "kqzvmwxjhdbpftu";

    /** Fifteen characters with a second kind of character. */
    private static final String FIFTEEN_MIXED = "kqzvmwxjhdbpft7";

    /** Eighteen plain lower case letters. */
    private static final String EIGHTEEN = "kqzvmwxjhdbpfturgn";

    /** The highest score. */
    private static final int TOP = 4;

    /** A score no policy can reach the range of. */
    private static final int ABOVE_THE_SCALE = 5;

    /** No account details. */
    private static final List<String> NO_CONTEXT = List.of();

    @Test
    void shouldAcceptFifteenCharactersWithSecondKind() {

        assertThat(POLICY.violations(FIFTEEN_MIXED, NO_CONTEXT)).isEmpty();
    }

    @Test
    void shouldRefuseFifteenPlainLowerCaseLettersAsTooGuessable() {

        assertThat(POLICY.violations(FIFTEEN, NO_CONTEXT)).containsExactly(PasswordPolicy.Violation.TOO_GUESSABLE);
        assertThat(PasswordPolicy.Violation.TOO_GUESSABLE.message()).contains("guess");
    }

    @Test
    void shouldAcceptEighteenPlainLowerCaseLetters() {

        assertThat(POLICY.violations(EIGHTEEN, NO_CONTEXT)).isEmpty();
    }

    @Test
    void shouldRefuseFewDistinctCharactersHoweverLong() {

        assertThat(POLICY.violations("abcabdabcabdabcabdabcabd", NO_CONTEXT))
            .contains(PasswordPolicy.Violation.TOO_GUESSABLE);
    }

    @Test
    void shouldScoreCaselessScriptByItsLargerAlphabet() {

        assertThat(PasswordScore.of("日本語のパスフレーズですよ長い")).isGreaterThanOrEqualTo(PasswordPolicy.DEFAULT_MIN_SCORE);
    }

    @Test
    void shouldLetTheOperatorRaiseLowerOrSwitchOffTheGate() {

        assertThat(new PasswordPolicy(password -> false, 0).violations(FIFTEEN, NO_CONTEXT)).isEmpty();
        assertThat(new PasswordPolicy(password -> false, 2).violations(FIFTEEN, NO_CONTEXT)).isEmpty();
        assertThat(new PasswordPolicy(password -> false, TOP).violations(EIGHTEEN, NO_CONTEXT))
            .containsExactly(PasswordPolicy.Violation.TOO_GUESSABLE);
    }

    @Test
    void shouldRefuseMinimumScoreOutsideTheScale() {

        assertThatThrownBy(() -> new PasswordPolicy(password -> false, -1))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new PasswordPolicy(password -> false, ABOVE_THE_SCALE))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldNotReportGuessabilityForPasswordThatIsTooShort() {

        assertThat(POLICY.violations(FIFTEEN.substring(1), NO_CONTEXT))
            .doesNotContain(PasswordPolicy.Violation.TOO_GUESSABLE);
    }
}
