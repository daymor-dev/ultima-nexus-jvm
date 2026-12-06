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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

import com.github.benmanes.caffeine.cache.Ticker;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Decision D6: the {@code ver} claim is compared on every request, with a per-subject cache whose time-to-live bounds
 * the revocation delay and which {@code forget} closes at once on the instance that ended the session.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SessionGenerationCheckTest {

    /** The claim naming the subject. */
    private static final String SUBJECT = "sub";

    /** The claim naming the session generation. */
    private static final String VERSION = "ver";

    private static Map<String, Object> claimsOf(final AccountFixture fixture, final TokenResponse pair) {

        return fixture.decode(pair.accessToken()).getClaims();
    }

    private static boolean accepts(final SessionGenerationCheck check, final Map<String, Object> claims) {

        return Boolean.TRUE.equals(Publishers.await(check.accepts(claims)));
    }

    @Test
    void shouldAcceptTokenOfTheCurrentGeneration() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final TokenResponse pair = fixture.signInAs(AccountFixture.USERNAME);

        assertThat(accepts(fixture.check, claimsOf(fixture, pair))).isTrue();
    }

    @Test
    void oldAccessTokenIs401WithinTtl() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        final TokenResponse pair = fixture.signInAs(AccountFixture.USERNAME);
        final Map<String, Object> claims = claimsOf(fixture, pair);
        assertThat(accepts(fixture.check, claims)).isTrue();

        Publishers.await(fixture.families.endAll(account.id()));

        assertThat(accepts(fixture.check, claims)).as("refused at once on the instance that ended the sessions")
            .isFalse();
    }

    @Test
    void anotherInstanceRefusesTheOldTokenOnceItsCacheExpires() {

        final AtomicLong nanos = new AtomicLong();
        final Ticker ticker = nanos::get;
        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        final SessionGenerationCheck otherInstance
            = new SessionGenerationCheck(fixture.accounts, fixture.states, fixture.settings, ticker);
        final Map<String, Object> claims = claimsOf(fixture, fixture.signInAs(AccountFixture.USERNAME));
        assertThat(accepts(otherInstance, claims)).isTrue();

        Publishers.await(fixture.families.endAll(account.id()));

        assertThat(accepts(otherInstance, claims)).as("still cached inside the time-to-live").isTrue();
        nanos.addAndGet(fixture.settings.claimCacheTtl().plusMillis(1).toNanos());
        assertThat(accepts(otherInstance, claims)).as("the window is the time-to-live").isFalse();
    }

    @Test
    void shouldNotCacheWhenTheTimeToLiveIsZero() {

        final AccountSettings noCache = AccountSettings.defaults().toBuilder().claimCacheTtl(Duration.ZERO).build();
        final AccountFixture fixture = new AccountFixture(noCache);
        final Account account = fixture.activeAccount();
        final Map<String, Object> claims = claimsOf(fixture, fixture.signInAs(AccountFixture.USERNAME));
        assertThat(accepts(fixture.check, claims)).isTrue();

        Publishers.await(fixture.states.advanceVersion(account.id()));

        assertThat(accepts(fixture.check, claims)).isFalse();
    }

    @Test
    void shouldRefuseTokenOfAnAccountThatWasSwitchedOff() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        final Map<String, Object> claims = claimsOf(fixture, fixture.signInAs(AccountFixture.USERNAME));
        fixture.accounts.put(new Account(account.id(), account.username(), account.email(), AccountStatus.DISABLED,
            account.passwordHash(), account.roles(), account.emailVerifiedAt()));
        fixture.check.forget(account.id());

        assertThat(accepts(fixture.check, claims)).isFalse();
    }

    @Test
    void shouldRefuseTokenOfAnAccountThatIsGone() {

        final AccountFixture fixture = new AccountFixture();

        assertThat(accepts(fixture.check, Map.of(SUBJECT, UUID.randomUUID().toString(), VERSION, 0))).isFalse();
    }

    @Test
    void shouldRefuseTokenWithoutVersionOrWithSubjectThatIsNotAnIdentifier() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();

        assertThat(accepts(fixture.check, Map.of(SUBJECT, account.id().toString()))).isFalse();
        assertThat(accepts(fixture.check, Map.of(SUBJECT, AccountFixture.USERNAME, VERSION, 0))).isFalse();
        assertThat(accepts(fixture.check, Map.of(VERSION, 0))).isFalse();
        assertThat(accepts(fixture.check, Map.of(SUBJECT, account.id().toString(), VERSION, "0"))).isFalse();
    }

    @Test
    void shouldAcceptGenerationWhateverNumberTypeTheDecoderGaveIt() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();

        assertThat(accepts(fixture.check, Map.of(SUBJECT, account.id().toString(), VERSION, 0L))).isTrue();
        assertThat(accepts(fixture.check, Map.of(SUBJECT, account.id().toString(), VERSION, 0))).isTrue();
    }

    @Test
    void shouldGiveVagueRefusalDescription() {

        assertThat(new AccountFixture().check.refusalDescription()).doesNotContain("version", "generation");
    }
}
