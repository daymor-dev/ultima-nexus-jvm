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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimePurpose;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredOneTimeToken;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The one-time codes: hashed at rest, single use, bound to a purpose and an account, short lived. */
class OneTimeTokenTest {

    /** The purpose the tests redeem for. */
    private static final String RESET = OneTimePurpose.PASSWORD_RESET.name();

    /** The minutes a reset code works. */
    private static final long RESET_MINUTES = 30;

    /** The minutes a password-change code works. */
    private static final long CHANGE_MINUTES = 15;

    /** The hours a verification code works, and the cap on any code. */
    private static final long DAY_HOURS = 24;

    /** More hours than any code may work. */
    private static final long TOO_MANY_HOURS = 25;

    /** The characters of a SHA-256 in hexadecimal. */
    private static final int HASH_LENGTH = 64;

    /** More characters than a code can have. */
    private static final int ABSURD_LENGTH = 1_000;

    /** The racers of the concurrent redemption. */
    private static final int RACERS = 16;

    private static FlowFixture fixture() {

        return new FlowFixture();
    }

    private static IssuedCode issue(final FlowFixture fixture, final UUID account) {

        return Publishers.await(fixture.codes.issue(account, RESET, Duration.ofMinutes(RESET_MINUTES), null));
    }

    @Test
    void secondRedemptionFails() {

        final FlowFixture fixture = fixture();
        final UUID account = UUID.randomUUID();
        final IssuedCode issued = issue(fixture, account);

        final StoredOneTimeToken first = Publishers.await(fixture.codes.redeem(issued.secret(), RESET, account));

        assertThat(first.accountId()).isEqualTo(account);
        assertThat(Publishers.failureOf(fixture.codes.redeem(issued.secret(), RESET, account)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void wrongPurposeFails() {

        final FlowFixture fixture = fixture();
        final UUID account = UUID.randomUUID();
        final IssuedCode issued = issue(fixture, account);

        assertThat(Publishers
            .failureOf(fixture.codes.redeem(issued.secret(), OneTimePurpose.EMAIL_VERIFICATION.name(), account)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
        assertThat(Publishers.await(fixture.codes.redeem(issued.secret(), RESET, account)).purpose()).isEqualTo(RESET);
    }

    @Test
    void expiredFails() {

        final FlowFixture fixture = fixture();
        final UUID account = UUID.randomUUID();
        final IssuedCode issued = issue(fixture, account);
        fixture.base.clock.advance(Duration.ofMinutes(RESET_MINUTES).plusSeconds(1));

        assertThat(Publishers.failureOf(fixture.codes.redeem(issued.secret(), RESET, account)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void storedValueIsHash() {

        final FlowFixture fixture = fixture();
        final UUID account = UUID.randomUUID();

        final IssuedCode issued = issue(fixture, account);

        final StoredOneTimeToken stored = fixture.oneTimeTokens.all().get(0);
        assertThat(stored.tokenHash()).isEqualTo(TokenSecrets.hash(issued.secret())).isNotEqualTo(issued.secret());
        assertThat(stored.tokenHash()).hasSize(HASH_LENGTH);
        assertThat(stored.toString()).doesNotContain(issued.secret()).doesNotContain(stored.tokenHash());
        assertThat(issued.toString()).doesNotContain(issued.secret());
    }

    @Test
    void codeIsBoundToItsAccount() {

        final FlowFixture fixture = fixture();
        final IssuedCode issued = issue(fixture, UUID.randomUUID());

        assertThat(Publishers.failureOf(fixture.codes.redeem(issued.secret(), RESET, UUID.randomUUID())))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void concurrentRedemptionHasOneWinner() throws InterruptedException, ExecutionException {

        final FlowFixture fixture = fixture();
        final UUID account = UUID.randomUUID();
        final IssuedCode issued = issue(fixture, account);
        final List<Callable<Boolean>> racers = new ArrayList<>();

        for (int racer = 0; racer < RACERS; racer++) {

            racers.add(() -> Publishers.failureOf(fixture.codes.redeem(issued.secret(), RESET, account)) == null);
        }
        int winners = 0;

        try (ExecutorService executor = Executors.newFixedThreadPool(RACERS)) {

            for (final Future<Boolean> result: executor.invokeAll(racers)) {

                if (result.get()) {

                    winners++;
                }
            }
        }

        assertThat(winners).isEqualTo(1);
    }

    @Test
    void issuingConsumesTheEarlierCodes() {

        final FlowFixture fixture = fixture();
        final UUID account = UUID.randomUUID();
        final IssuedCode earlier = issue(fixture, account);

        final IssuedCode latest = issue(fixture, account);

        assertThat(Publishers.failureOf(fixture.codes.redeem(earlier.secret(), RESET, account)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
        assertThat(Publishers.await(fixture.codes.redeem(latest.secret(), RESET, account)).accountId())
            .isEqualTo(account);
    }

    @Test
    void shouldRefuseLifetimeBeyondTheCap() {

        final FlowFixture fixture = fixture();
        final UUID account = UUID.randomUUID();

        assertThatThrownBy(
            () -> Publishers.await(fixture.codes.issue(account, RESET, Duration.ofHours(TOO_MANY_HOURS), null)))
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(
            () -> OneTimeSettings.defaults().toBuilder().passwordReset(Duration.ofHours(TOO_MANY_HOURS)).build())
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OneTimeSettings.defaults().toBuilder().verification(Duration.ZERO).build())
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseAnAbsurdlyLongOrEmptyCodeWithoutTouchingTheStore() {

        final FlowFixture fixture = fixture();

        assertThat(Publishers.failureOf(fixture.codes.redeem("", RESET, null)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
        assertThat(Publishers.failureOf(fixture.codes.redeem("a".repeat(ABSURD_LENGTH), RESET, null)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void shouldDefaultToShortLifetimesAndNoneAboveOneDay() {

        final OneTimeSettings settings = OneTimeSettings.defaults();

        assertThat(settings.lifetimeOf(OneTimePurpose.PASSWORD_RESET)).isEqualTo(Duration.ofMinutes(RESET_MINUTES));
        assertThat(settings.lifetimeOf(OneTimePurpose.PASSWORD_CHANGE)).isEqualTo(Duration.ofMinutes(CHANGE_MINUTES));
        assertThat(settings.lifetimeOf(OneTimePurpose.EMAIL_CHANGE)).isEqualTo(Duration.ofHours(1));
        assertThat(settings.lifetimeOf(OneTimePurpose.EMAIL_VERIFICATION)).isEqualTo(Duration.ofHours(DAY_HOURS));
        assertThat(settings.resendInterval()).isEqualTo(Duration.ofMinutes(1));

        for (final OneTimePurpose purpose: OneTimePurpose.values()) {

            assertThat(settings.lifetimeOf(purpose)).isLessThanOrEqualTo(OneTimeSettings.MAXIMUM);
        }
    }
}
