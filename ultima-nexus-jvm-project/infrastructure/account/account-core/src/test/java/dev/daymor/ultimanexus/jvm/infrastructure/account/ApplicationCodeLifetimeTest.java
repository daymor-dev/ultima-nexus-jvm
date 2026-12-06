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

import java.time.Duration;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimePurpose;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * An application's own purposes may live longer than the module's 24 hours, up to a limit the operator sets and a hard
 * cap of the module, without loosening the module's own purposes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApplicationCodeLifetimeTest {

    /** An unsubscribe link in a newsletter. */
    private static final String UNSUBSCRIBE = "UNSUBSCRIBE";

    /** The lifetime an application needs for its unsubscribe codes. */
    private static final Duration NINETY_DAYS = Duration.ofDays(90);

    /** A little more than the module's own purposes may work. */
    private static final Duration OVER_A_DAY = Duration.ofHours(OneTimeSettings.MAXIMUM.toHours() + 1);

    /** The hard cap, in days. */
    private static final long HARD_CAP_DAYS = 365;

    /** More than the hard cap. */
    private static final Duration BEYOND_THE_CAP = Duration.ofDays(366);

    private static OneTimeTokenService service(final AccountFixture base, final Duration applicationMaximum) {

        final OneTimeSettings settings
            = OneTimeSettings.defaults().toBuilder().applicationMaximum(applicationMaximum).build();

        return new OneTimeTokenService(new InMemoryOneTimeTokens(), settings, base.clock);
    }

    @Test
    void shouldIssueApplicationCodeForNinetyDaysWhenTheOperatorAllowsIt() {

        final AccountFixture base = new AccountFixture();
        final OneTimeTokenService codes = service(base, NINETY_DAYS);
        final UUID account = UUID.randomUUID();
        final IssuedCode issued = Publishers.await(codes.issue(account, UNSUBSCRIBE, NINETY_DAYS, null));

        base.clock.advance(NINETY_DAYS.minusMinutes(1));

        assertThat(Publishers.await(codes.redeem(issued.secret(), UNSUBSCRIBE, account)).accountId())
            .isEqualTo(account);
    }

    @Test
    void shouldRefuseApplicationCodeAfterItsLifetime() {

        final AccountFixture base = new AccountFixture();
        final OneTimeTokenService codes = service(base, NINETY_DAYS);
        final UUID account = UUID.randomUUID();
        final IssuedCode issued = Publishers.await(codes.issue(account, UNSUBSCRIBE, NINETY_DAYS, null));

        base.clock.advance(NINETY_DAYS.plusSeconds(1));

        assertThat(Publishers.failureOf(codes.redeem(issued.secret(), UNSUBSCRIBE, account)))
            .isInstanceOf(OneTimeTokenRefusedException.class);
    }

    @Test
    void shouldKeepTheDayLimitForApplicationCodesUnlessTheOperatorRaisesIt() {

        final AccountFixture base = new AccountFixture();
        final OneTimeTokenService codes
            = new OneTimeTokenService(new InMemoryOneTimeTokens(), OneTimeSettings.defaults(), base.clock);

        assertThat(OneTimeSettings.defaults().applicationMaximum()).isEqualTo(OneTimeSettings.MAXIMUM);
        assertThatThrownBy(() -> Publishers.await(codes.issue(UUID.randomUUID(), UNSUBSCRIBE, OVER_A_DAY, null)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseApplicationCodeAboveTheOperatorsMaximum() {

        final AccountFixture base = new AccountFixture();
        final OneTimeTokenService codes = service(base, NINETY_DAYS);

        assertThatThrownBy(
            () -> Publishers.await(codes.issue(UUID.randomUUID(), UNSUBSCRIBE, NINETY_DAYS.plusSeconds(1), null)))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseAnOperatorMaximumAboveTheHardCapOrBelowTheModulesDay() {

        assertThat(OneTimeSettings.APPLICATION_HARD_CAP).isEqualTo(Duration.ofDays(HARD_CAP_DAYS));
        assertThatThrownBy(() -> OneTimeSettings.defaults().toBuilder().applicationMaximum(BEYOND_THE_CAP).build())
            .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> OneTimeSettings.defaults()
            .toBuilder()
            .applicationMaximum(OneTimeSettings.MAXIMUM.minusSeconds(1))
            .build()).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldNeverLengthenModulePurposeThroughTheApplicationApi() {

        final AccountFixture base = new AccountFixture();
        final OneTimeTokenService codes = service(base, NINETY_DAYS);

        for (final OneTimePurpose purpose: OneTimePurpose.values()) {

            assertThatThrownBy(() -> Publishers.await(codes.issue(UUID.randomUUID(), purpose.name(), OVER_A_DAY, null)))
                .as(purpose.name())
                .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Test
    void shouldKeepOnlyTheHashOfLongLivedCode() {

        final AccountFixture base = new AccountFixture();
        final InMemoryOneTimeTokens store = new InMemoryOneTimeTokens();
        final OneTimeTokenService codes = new OneTimeTokenService(store,
            OneTimeSettings.defaults().toBuilder().applicationMaximum(NINETY_DAYS).build(), base.clock);
        final IssuedCode issued = Publishers.await(codes.issue(UUID.randomUUID(), UNSUBSCRIBE, NINETY_DAYS, null));

        assertThat(store.all()).singleElement().satisfies(stored -> {

            assertThat(stored.tokenHash()).isNotEqualTo(issued.secret());
            assertThat(stored.expiresAt()).isEqualTo(base.clock.instant().plus(NINETY_DAYS));
        });
    }
}
