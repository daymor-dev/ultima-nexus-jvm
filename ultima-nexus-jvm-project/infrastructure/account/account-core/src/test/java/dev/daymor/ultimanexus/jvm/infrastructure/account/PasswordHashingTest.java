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

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Decision D1: Argon2id at or above the OWASP minimum, {@code {bcrypt}} read-only, and a hash weaker than the
 * configured cost reported for replacement.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PasswordHashingTest {

    /** Reads the parameters out of a PHC string. */
    private static final Pattern PHC
        = Pattern.compile("^\\{argon2}\\$argon2id\\$v=19\\$m=(\\d+),t=(\\d+),p=(\\d+)\\$.+");

    /** The password under test. */
    private static final String PASSWORD = "kqzvmwxjhdbpftu";

    /** The OWASP minimum memory, in KiB. */
    private static final int OWASP_MEMORY_KIB = 19_456;

    /** The group of the memory in a PHC string. */
    private static final int MEMORY = 1;

    /** The group of the iterations in a PHC string. */
    private static final int ITERATIONS = 2;

    /** The group of the lanes in a PHC string. */
    private static final int LANES = 3;

    /** The salt, in bytes, of an earlier system's hash. */
    private static final int SALT_BYTES = 16;

    /** The output, in bytes, of an earlier system's hash. */
    private static final int HASH_BYTES = 32;

    /** What Spring's own 5.8 defaults cost, below the OWASP minimum. */
    private static final int SPRING_MEMORY_KIB = 16_384;

    /** The cost of a stronger configuration than the minimum. */
    private static final int STRONGER_MEMORY_KIB = 32_768;

    /** The iterations of a stronger configuration than the minimum. */
    private static final int STRONGER_ITERATIONS = 3;

    private static Matcher parameters(final String hash) {

        final Matcher matcher = PHC.matcher(hash);

        assertThat(matcher.matches()).as("a PHC Argon2id string: %s", hash).isTrue();
        return matcher;
    }

    @Test
    void newHashUsesAtLeastOwaspMinimum() {

        final Matcher parameters = parameters(AccountFixture.sharedHashing().encode(PASSWORD));

        assertThat(Integer.parseInt(parameters.group(MEMORY))).isGreaterThanOrEqualTo(OWASP_MEMORY_KIB);
        assertThat(Integer.parseInt(parameters.group(ITERATIONS))).isGreaterThanOrEqualTo(2);
        assertThat(Integer.parseInt(parameters.group(LANES))).isGreaterThanOrEqualTo(1);
    }

    @Test
    void shouldRefuseConfigurationBelowTheOwaspMinimum() {

        assertThatIllegalArgumentException().isThrownBy(() -> new PasswordHashing(SPRING_MEMORY_KIB, 2, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new PasswordHashing(OWASP_MEMORY_KIB, 1, 1));
        assertThatIllegalArgumentException().isThrownBy(() -> new PasswordHashing(OWASP_MEMORY_KIB, 2, 0));
    }

    @Test
    void shouldVerifyWhatItEncodedAndNothingElse() {

        final PasswordHashing hashing = AccountFixture.sharedHashing();
        final String stored = hashing.encode(PASSWORD);

        assertThat(hashing.matches(PASSWORD, stored)).isTrue();
        assertThat(hashing.matches(PASSWORD + " ", stored)).isFalse();
        assertThat(hashing.matches(PASSWORD.toUpperCase(Locale.ROOT), stored)).isFalse();
    }

    @Test
    void shouldNeverStoreThePasswordInTheClear() {

        assertThat(AccountFixture.sharedHashing().encode(PASSWORD)).doesNotContain(PASSWORD);
    }

    @Test
    void shouldSaltEveryHash() {

        final PasswordHashing hashing = AccountFixture.sharedHashing();

        assertThat(hashing.encode(PASSWORD)).isNotEqualTo(hashing.encode(PASSWORD));
    }

    @Test
    void shouldNotAskForFreshHashThatIsAtTheConfiguredCost() {

        final PasswordHashing hashing = AccountFixture.sharedHashing();

        assertThat(hashing.needsRehash(hashing.encode(PASSWORD))).isFalse();
    }

    @Test
    void shouldAskToReplaceAnArgon2HashWeakerThanTheConfiguredCost() {

        final String weak
            = "{argon2}" + new Argon2PasswordEncoder(SALT_BYTES, HASH_BYTES, 1, SPRING_MEMORY_KIB, 2).encode(PASSWORD);
        final PasswordHashing hashing = AccountFixture.sharedHashing();

        assertThat(hashing.matches(PASSWORD, weak)).isTrue();
        assertThat(hashing.needsRehash(weak)).isTrue();
    }

    @Test
    void shouldVerifyBcryptHashAndAskToReplaceIt() {

        final String legacy = "{bcrypt}" + new BCryptPasswordEncoder().encode(PASSWORD);
        final PasswordHashing hashing = AccountFixture.sharedHashing();

        assertThat(hashing.matches(PASSWORD, legacy)).isTrue();
        assertThat(hashing.needsRehash(legacy)).isTrue();
    }

    @Test
    void shouldRefuseStoredFormNoEncoderReads() {

        assertThat(AccountFixture.sharedHashing().matches(PASSWORD, "plain")).isFalse();
        assertThat(AccountFixture.sharedHashing().matches(PASSWORD, "{unknown}abc")).isFalse();
    }

    @Test
    void dummyHashIsGeneratedAtTheConfiguredCost() {

        final PasswordHashing stronger = new PasswordHashing(STRONGER_MEMORY_KIB, STRONGER_ITERATIONS, 1);
        final Matcher parameters = parameters(stronger.dummyHash());

        assertThat(Integer.parseInt(parameters.group(MEMORY))).isEqualTo(STRONGER_MEMORY_KIB);
        assertThat(Integer.parseInt(parameters.group(ITERATIONS))).isEqualTo(STRONGER_ITERATIONS);
    }

    @Test
    void dummyHashIsDifferentForEveryService() {

        assertThat(PasswordHashing.withDefaults().dummyHash()).isNotEqualTo(PasswordHashing.withDefaults().dummyHash());
    }
}
