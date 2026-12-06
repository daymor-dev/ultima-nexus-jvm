/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.account;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The messages, the stored forms and the refusals of the credential flows. */
class CredentialContractsTest {

    /** The address the tests use. */
    private static final String MAIL_ADDRESS = "m@example.org";

    /** The username the tests use. */
    private static final String NAME = "malcolm";

    /** The first reason. */
    private static final String FIRST = "first";

    /** The second reason. */
    private static final String SECOND = "second";

    /** The instant the tests start from. */
    private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

    /** A hash that must never appear in a log line. */
    private static final String HASH = "9f86d081884c7d659a2feaa0c55ad015a3bf4f1b2b0b822cd15d6c15b0f00a08";

    /** A code that must never appear in a log line. */
    private static final String CODE = "c0de-0123456789-abcdef";

    /** The purpose the tests use. */
    private static final String PURPOSE = "PASSWORD_RESET";

    /** The minutes a code works in the tests. */
    private static final long MINUTES = 30;

    private static StoredOneTimeToken stored(final Instant expiresAt, final Instant consumedAt) {

        return new StoredOneTimeToken(UUID.randomUUID(), PURPOSE, HASH, expiresAt, consumedAt, MAIL_ADDRESS, NOW);
    }

    @Test
    void shouldRedeemOnlyAnUnusedUnexpiredCodeOfTheSamePurpose() {

        final StoredOneTimeToken fresh = stored(NOW.plusSeconds(1), null);

        assertThat(fresh.isRedeemableFor(PURPOSE, NOW)).isTrue();
        assertThat(fresh.isRedeemableFor("EMAIL_VERIFICATION", NOW)).isFalse();
        assertThat(fresh.isRedeemableFor(PURPOSE, NOW.plusSeconds(1))).as("at the instant it expires").isFalse();
        assertThat(stored(NOW.plusSeconds(1), NOW).isRedeemableFor(PURPOSE, NOW)).isFalse();
    }

    @Test
    void shouldNotPrintTheHashTheAddressTheCodeOrThePassword() {

        assertThat(stored(NOW.plusSeconds(1), null).toString()).doesNotContain(HASH).doesNotContain(MAIL_ADDRESS);
        assertThat(new AccountMail(AccountMailType.RESET_PASSWORD, MAIL_ADDRESS, NAME, CODE,
            Duration.ofMinutes(MINUTES), Locale.ENGLISH).toString()).doesNotContain(CODE).doesNotContain(MAIL_ADDRESS);
        assertThat(new RegisterRequest(NAME, MAIL_ADDRESS, CODE, Locale.ENGLISH).toString()).doesNotContain(CODE)
            .doesNotContain(MAIL_ADDRESS);
    }

    @Test
    void shouldKnowWhichMailsCarryCode() {

        assertThat(AccountMailType.VERIFY_EMAIL.carriesCode()).isTrue();
        assertThat(AccountMailType.EMAIL_WAS_CHANGED.carriesCode()).isTrue();
        assertThat(AccountMailType.ADDRESS_ALREADY_REGISTERED.carriesCode()).isFalse();
        assertThat(AccountMailType.PASSWORD_WAS_CHANGED.carriesCode()).isFalse();
    }

    @Test
    void shouldKeepTheReasonsOfAnInvalidRequestImmutable() {

        final List<String> reasons = new ArrayList<>(List.of(FIRST, SECOND));
        final InvalidAccountRequestException refusal = new InvalidAccountRequestException(reasons);
        reasons.clear();

        assertThat(refusal.reasons()).containsExactly(FIRST, SECOND);
        assertThat(refusal.getMessage()).isEqualTo("first second");
        assertThat(refusal.getCode()).isEqualTo(InvalidAccountRequestException.CODE);
        assertThatThrownBy(() -> refusal.reasons().add("third")).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRefuseWithoutSayingWhy() {

        assertThat(new OneTimeTokenRefusedException().getMessage()).doesNotContainIgnoringCase("expired")
            .doesNotContainIgnoringCase("used")
            .doesNotContainIgnoringCase("purpose");
        assertThat(new RegistrationClosedException().getCode()).isEqualTo("registration_closed");
        assertThat(new AccountConflictException(new IllegalStateException("23505")).getCause()).isNotNull();
    }

    @Test
    void shouldRequireTheComponentsOfTheMessages() {

        assertThatNullPointerException().isThrownBy(() -> new RegisterRequest("a", "b", "c", null));
        assertThatNullPointerException()
            .isThrownBy(() -> new AccountMail(AccountMailType.VERIFY_EMAIL, "a", null, null, null, null));
        assertThatNullPointerException()
            .isThrownBy(() -> new StoredOneTimeToken(null, PURPOSE, HASH, NOW, null, null, NOW));
        assertThatThrownBy(() -> new ComposedMail("one\ntwo", "body")).isInstanceOf(IllegalArgumentException.class);
    }
}
