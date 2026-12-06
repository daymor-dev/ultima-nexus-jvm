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

import java.time.Instant;
import java.util.Set;
import java.util.UUID;

import org.springframework.security.oauth2.jwt.Jwt;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRequest;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;

/**
 * The services of the account core wired over in-memory stores and a clock the test moves.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class AccountFixture {

    /** The password of every account the fixture creates. */
    static final String PASSWORD = "kqzvmwxjhdbpfturgn";

    /** A password nobody has. */
    static final String WRONG_PASSWORD = "wnzcvjmqrbtyhgl";

    /** The username of the default account. */
    static final String USERNAME = "malcolm";

    /** Hashing is slow by design; the tests share one service at the OWASP minimum. */
    private static final PasswordHashing HASHING = PasswordHashing.withDefaults();

    /** The clock. */
    final MutableClock clock = new MutableClock(Instant.parse("2026-01-01T00:00:00Z"));

    /** The accounts. */
    final InMemoryAccounts accounts = new InMemoryAccounts();

    /** The sign-in states. */
    final InMemorySignInStates states = new InMemorySignInStates();

    /** The sign-in sessions. */
    final InMemorySignInSessions sessions = new InMemorySignInSessions();

    /** The refresh tokens. */
    final InMemoryRefreshTokens tokens = new InMemoryRefreshTokens();

    /** Every event published. */
    final RecordedEvents events = new RecordedEvents();

    /** The settings in force. */
    final AccountSettings settings;

    /** The token issuer. */
    final TokenIssuer issuer;

    /** The check applied to every access token. */
    final SessionGenerationCheck check;

    /** The refresh families. */
    final RefreshFamilies families;

    /** The sign-in service. */
    final SignInService signIn;

    /** The step-up service. */
    final StepUp stepUp;

    /** Signs and decodes the tokens. */
    private final SigningSupport jwt = new SigningSupport();

    AccountFixture() {

        this(AccountSettings.defaults());
    }

    AccountFixture(final AccountSettings settings) {

        this(settings, HASHING);
    }

    AccountFixture(final AccountSettings settings, final PasswordHashing hashing) {

        this.settings = settings;
        issuer = new TokenIssuer(jwt.encoder(), settings, clock);
        check = new SessionGenerationCheck(accounts, states, settings);
        families = new RefreshFamilies(tokens, sessions, states, accounts, issuer, check, events);
        signIn = new SignInService(accounts, states, hashing, families, settings, clock, events);
        stepUp = new StepUp(signIn, sessions, states, issuer, settings, clock, events);
    }

    static PasswordHashing sharedHashing() {

        return HASHING;
    }

    Account account(final String username, final AccountStatus status) {

        return accounts.put(new Account(UUID.randomUUID(), username, username + "@example.org", status,
            HASHING.encode(PASSWORD), Set.of("USER"), clock.instant()));
    }

    Account activeAccount() {

        return account(USERNAME, AccountStatus.ACTIVE);
    }

    Jwt decode(final String accessToken) {

        return jwt.decode(accessToken);
    }

    TokenResponse signInAs(final String username) {

        return Publishers.await(signIn.signIn(new SignInRequest(username, PASSWORD)));
    }
}
