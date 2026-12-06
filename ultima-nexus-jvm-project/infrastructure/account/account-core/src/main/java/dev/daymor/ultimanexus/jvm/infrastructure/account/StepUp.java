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

import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInSessions;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInState;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;
import dev.daymor.ultimanexus.jvm.application.contract.account.StepUpRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Asks a sensitive action for a recent authentication, and lets the person give one.
 *
 * <p>
 * A session token proves that a device was once signed in; changing an address or a password, or deleting the
 * account, needs more than that (OWASP ASVS 5.0 7.5.1, 7.5.3). {@link #require} reads the {@code auth_time} claim
 * and refuses with {@link StepUpRequiredException} when it is older than
 * {@link AccountSettings#stepUpMaxAge()} or absent: an adapter answers {@code 401} with the RFC 9470 challenge
 * {@code insufficient_user_authentication}. A refresh never advances {@code auth_time}, so a session that merely
 * stayed alive cannot satisfy it; {@link #reauthenticate} does, after a password check that counts towards the same
 * backoff as a sign-in.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> allowed = stepUp.require(jwt.getClaims());
 *
 * Flow.Publisher<String> fresh = stepUp.reauthenticate(accountId, sessionId, currentPassword);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class StepUp {

    /** Checks the password. */
    private final SignInService signIn;

    /** Records the new authentication time. */
    private final SignInSessions sessions;

    /** Gives the session generation for the new token. */
    private final SignInStates states;

    /** Signs the fresh access token. */
    private final TokenIssuer issuer;

    /** Gives the window. */
    private final AccountSettings settings;

    /** Stamps the new authentication time. */
    private final Clock clock;

    /** Reports what happened. */
    private final AccountEventPublisher events;

    /**
     * Creates the service.
     *
     * @param signIn   checks the password.
     * @param sessions records the new authentication time.
     * @param states   gives the session generation for the new token.
     * @param issuer   signs the fresh access token.
     * @param settings gives the window.
     * @param clock    stamps the new authentication time.
     * @param events   the application's listener.
     */
    public StepUp(
        final SignInService signIn, final SignInSessions sessions, final SignInStates states, final TokenIssuer issuer,
        final AccountSettings settings, final Clock clock, final AccountEvents events) {

        this.signIn = Objects.requireNonNull(signIn, "signIn");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.states = Objects.requireNonNull(states, "states");
        this.issuer = Objects.requireNonNull(issuer, "issuer");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = Objects.requireNonNull(clock, "clock");
        this.events = new AccountEventPublisher(events, clock);
    }

    /**
     * Requires an authentication within the window.
     *
     * @param  claims the decoded, signature-verified claims of the access token.
     * @return        a publisher completing when the authentication is recent enough, or failing with
     *                {@link StepUpRequiredException}.
     */
    public Flow.Publisher<Void> require(final Map<String, Object> claims) {

        final Instant authenticatedAt = authTimeOf(claims.get(TokenIssuer.AUTH_TIME_CLAIM));
        final Instant oldest = clock.instant().minus(settings.stepUpMaxAge());

        if (authenticatedAt == null || authenticatedAt.isBefore(oldest)) {

            return ReactorFlow.toFlow(Mono.error(new StepUpRequiredException(settings.stepUpMaxAge())));
        }
        return ReactorFlow.toFlow(Mono.empty());
    }

    /**
     * Gives a fresh authentication after a password check.
     *
     * @param  accountId the signed-in account.
     * @param  sessionId the {@code sid} claim of its access token.
     * @param  password  the current password.
     * @return           a publisher emitting a new access token whose {@code auth_time} is now, or failing with
     *                   {@link SignInRefusedException} for a wrong password or a session that is not the account's.
     */
    public Flow.Publisher<String> reauthenticate(final UUID accountId, final UUID sessionId, final String password) {

        final Instant now = clock.instant();

        return ReactorFlow.toFlow(ReactorFlow.toMono(signIn.verifyPassword(accountId, password))
            .flatMap(account -> ReactorFlow.toMono(sessions.markAuthenticated(sessionId, accountId, now))
                .filter(Boolean::booleanValue)
                .switchIfEmpty(Mono.error(SignInRefusedException::new))
                .then(token(account, sessionId, now))));
    }

    private Mono<String> token(final Account account, final UUID sessionId, final Instant now) {

        return ReactorFlow.toMono(states.current(account.id()))
            .map(SignInState::tokenVersion)
            .map(version -> issuer.accessToken(account, sessionId, version, now))
            .doOnNext(token -> events.publish(AccountEventType.REAUTHENTICATED, account.id()));
    }

    private static @Nullable Instant authTimeOf(final @Nullable Object claim) {

        if (claim instanceof final Instant instant) {

            return instant;
        }

        if (claim instanceof final Number seconds) {

            return Instant.ofEpochSecond(seconds.longValue());
        }
        return null;
    }
}
