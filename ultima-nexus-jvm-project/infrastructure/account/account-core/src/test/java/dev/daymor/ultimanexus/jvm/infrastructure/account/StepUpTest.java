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

import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Decision D10: a sensitive action needs a recent {@code auth_time}; a refresh never advances it; a password check
 * does; the refusal is the RFC 9470 challenge.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StepUpTest {

    /** The step-up window, in minutes. */
    private static final long WINDOW_MINUTES = 5;

    /** A time inside the window, in minutes. */
    private static final long INSIDE_MINUTES = 4;

    /** A time far outside the window, in minutes. */
    private static final long FAR_MINUTES = 10;

    /** A second account's username. */
    private static final String OTHER = "someone-else";

    private static Map<String, Object> claims(final AccountFixture fixture, final String accessToken) {

        return fixture.decode(accessToken).getClaims();
    }

    @Test
    void shouldAcceptFreshSignIn() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final TokenResponse pair = fixture.signInAs(AccountFixture.USERNAME);

        Publishers.await(fixture.stepUp.require(claims(fixture, pair.accessToken())));
    }

    @Test
    void staleTokenGetsInsufficientUserAuthentication() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final TokenResponse pair = fixture.signInAs(AccountFixture.USERNAME);
        fixture.clock.advance(Duration.ofMinutes(WINDOW_MINUTES).plusSeconds(1));

        final Throwable refusal = Publishers.failureOf(fixture.stepUp.require(claims(fixture, pair.accessToken())));

        assertThat(refusal).isInstanceOfSatisfying(StepUpRequiredException.class, stepUp -> {

            assertThat(stepUp.getCode()).isEqualTo("insufficient_user_authentication");
            assertThat(stepUp.maxAge()).isEqualTo(Duration.ofMinutes(WINDOW_MINUTES));
        });
    }

    @Test
    void shouldRefuseTokenWithoutAuthenticationTime() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        final String token = fixture.issuer.accessToken(account, UUID.randomUUID(), 0L, null);

        assertThat(Publishers.failureOf(fixture.stepUp.require(claims(fixture, token))))
            .isInstanceOf(StepUpRequiredException.class);
    }

    @Test
    void refreshDoesNotAdvanceAuthTime() {

        final AccountFixture fixture = new AccountFixture();
        fixture.activeAccount();
        final TokenResponse first = fixture.signInAs(AccountFixture.USERNAME);
        final long signedIn
            = fixture.decode(first.accessToken()).<Number>getClaim(TokenIssuer.AUTH_TIME_CLAIM).longValue();
        fixture.clock.advance(Duration.ofMinutes(INSIDE_MINUTES));

        final TokenResponse refreshed = Publishers.await(fixture.families.refresh(first.refreshToken()));
        final Jwt claims = fixture.decode(refreshed.accessToken());

        assertThat(claims.<Number>getClaim(TokenIssuer.AUTH_TIME_CLAIM).longValue()).isEqualTo(signedIn);
        fixture.clock.advance(Duration.ofMinutes(2));
        assertThat(Publishers.failureOf(fixture.stepUp.require(claims.getClaims())))
            .as("six minutes after the password, however fresh the access token")
            .isInstanceOf(StepUpRequiredException.class);
    }

    @Test
    void reauthenticationAdvancesAuthTimeAndSurvivesRefresh() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        final TokenResponse first = fixture.signInAs(AccountFixture.USERNAME);
        final UUID session = UUID.fromString(fixture.decode(first.accessToken()).getClaim(TokenIssuer.SESSION_CLAIM));
        fixture.clock.advance(Duration.ofMinutes(FAR_MINUTES));

        final String fresh
            = Publishers.await(fixture.stepUp.reauthenticate(account.id(), session, AccountFixture.PASSWORD));
        final TokenResponse refreshed = Publishers.await(fixture.families.refresh(first.refreshToken()));

        Publishers.await(fixture.stepUp.require(claims(fixture, fresh)));
        Publishers.await(fixture.stepUp.require(claims(fixture, refreshed.accessToken())));
    }

    @Test
    void shouldRefuseWrongPasswordAndCountItTowardsTheBackoff() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        final UUID session = UUID.fromString(fixture.decode(fixture.signInAs(AccountFixture.USERNAME).accessToken())
            .getClaim(TokenIssuer.SESSION_CLAIM));

        final Throwable refusal
            = Publishers.failureOf(fixture.stepUp.reauthenticate(account.id(), session, AccountFixture.WRONG_PASSWORD));

        assertThat(refusal).isInstanceOf(SignInRefusedException.class);
        assertThat(Publishers.await(fixture.states.current(account.id())).failedAttempts()).isEqualTo(1);
    }

    @Test
    void shouldRefuseSessionThatIsNotTheAccounts() {

        final AccountFixture fixture = new AccountFixture();
        final Account account = fixture.activeAccount();
        fixture.account(OTHER, AccountStatus.ACTIVE);
        final UUID foreign = UUID
            .fromString(fixture.decode(fixture.signInAs(OTHER).accessToken()).getClaim(TokenIssuer.SESSION_CLAIM));

        final Throwable refusal
            = Publishers.failureOf(fixture.stepUp.reauthenticate(account.id(), foreign, AccountFixture.PASSWORD));

        assertThat(refusal).isInstanceOf(SignInRefusedException.class);
    }

    @Test
    void shouldReadAuthenticationTimeGivenAsAnInstantOrNumber() {

        final AccountFixture fixture = new AccountFixture();
        final long now = fixture.clock.instant().getEpochSecond();

        Publishers.await(fixture.stepUp.require(Map.of(TokenIssuer.AUTH_TIME_CLAIM, now)));
        Publishers.await(fixture.stepUp.require(Map.of(TokenIssuer.AUTH_TIME_CLAIM, fixture.clock.instant())));
        assertThat(Publishers.failureOf(fixture.stepUp.require(Map.of(TokenIssuer.AUTH_TIME_CLAIM, "yesterday"))))
            .isInstanceOf(StepUpRequiredException.class);
    }
}
