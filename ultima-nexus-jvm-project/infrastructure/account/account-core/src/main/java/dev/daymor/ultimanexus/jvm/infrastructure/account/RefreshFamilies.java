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
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEventType;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountEvents;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.RefreshTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInSessions;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInState;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredRefreshToken;
import dev.daymor.ultimanexus.jvm.application.contract.account.TokenResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Opens, rotates and ends the families of refresh tokens behind a signed-in session.
 *
 * <p>
 * A refresh token is opaque, single use and stored as its SHA-256. Presenting one rotates it: the old token is spent
 * and a new one joins the same family. Presenting a spent token proves that two parties hold it, so the whole family
 * is revoked (RFC 9700). Whichever of two concurrent presentations the database's conditional update lets through
 * spends the token and the other is refused; a presentation that arrives after the token was spent revokes the
 * family.
 * </p>
 *
 * <p>
 * A family has two ends. A token is idle for at most {@link AccountSettings#refreshIdleLifetime()}, and the family
 * ends {@link AccountSettings#refreshFamilyLifetime()} after the sign-in whatever the activity: a rotation never
 * extends a token past the family's end (RFC 10017). A refresh never advances {@code auth_time}.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<TokenResponse> pair = families.open(account);
 *
 * Flow.Publisher<TokenResponse> next = families.refresh(pair.refreshToken());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RefreshFamilies {

    /** The longest refresh token a caller may present, so no one asks for a hash of a book. */
    private static final int MAX_PRESENTED_LENGTH = 256;

    /** Stores the refresh tokens. */
    private final RefreshTokens tokens;

    /** Records when each sign-in last authenticated. */
    private final SignInSessions sessions;

    /** Gives the session generation. */
    private final SignInStates states;

    /** Finds the account a token belongs to. */
    private final AccountDirectory directory;

    /** Signs the access token. */
    private final TokenIssuer issuer;

    /** Forgets a cached generation once sessions end. */
    private final SessionGenerationCheck generations;

    /** Gives the lifetimes. */
    private final AccountSettings settings;

    /** Stamps tokens and events. */
    private final Clock clock;

    /** Reports what happened. */
    private final AccountEventPublisher events;

    /**
     * Creates the service.
     *
     * @param tokens      stores the refresh tokens.
     * @param sessions    records when each sign-in last authenticated.
     * @param states      gives the session generation.
     * @param directory   finds the account a token belongs to.
     * @param issuer      signs the access token and gives the lifetimes and the clock.
     * @param generations forgets a cached generation once sessions end.
     * @param events      the application's listener.
     */
    public RefreshFamilies(
        final RefreshTokens tokens, final SignInSessions sessions, final SignInStates states,
        final AccountDirectory directory, final TokenIssuer issuer, final SessionGenerationCheck generations,
        final AccountEvents events) {

        this.tokens = Objects.requireNonNull(tokens, "tokens");
        this.sessions = Objects.requireNonNull(sessions, "sessions");
        this.states = Objects.requireNonNull(states, "states");
        this.directory = Objects.requireNonNull(directory, "directory");
        this.issuer = Objects.requireNonNull(issuer, "issuer");
        this.generations = Objects.requireNonNull(generations, "generations");
        this.settings = issuer.lifetimes();
        this.clock = issuer.timeSource();
        this.events = new AccountEventPublisher(events, clock);
    }

    /**
     * Opens a new family for an account that has just proved who it is.
     *
     * @param  account the signed-in account.
     * @return         a publisher emitting the first pair; {@code auth_time} is now.
     */
    public Flow.Publisher<TokenResponse> open(final Account account) {

        return ReactorFlow.toFlow(openFamily(account));
    }

    /**
     * Opens a new family that continues an earlier authentication, for a pair handed back after a change that ends
     * every other session: the new family is exactly as recent as the sign-in it replaces, never more.
     *
     * @param  account         the account.
     * @param  authenticatedAt when the replaced sign-in last authenticated, or {@code null} when unknown.
     * @return                 a publisher emitting the first pair.
     */
    public
        Flow.Publisher<TokenResponse> openContinuing(final Account account, final @Nullable Instant authenticatedAt) {

        return ReactorFlow.toFlow(openFamily(account, authenticatedAt));
    }

    /**
     * Exchanges a presented refresh token for a new pair.
     *
     * @param  presented the refresh token as the client holds it.
     * @return           a publisher emitting the new pair, or failing with {@link RefreshRefusedException} for every
     *                   cause: unknown, spent, revoked, expired, past the family's end, or an account that may no
     *                   longer sign in.
     */
    public Flow.Publisher<TokenResponse> refresh(final String presented) {

        if (presented.isEmpty() || presented.length() > MAX_PRESENTED_LENGTH) {

            return ReactorFlow.toFlow(Mono.error(new RefreshRefusedException()));
        }
        return ReactorFlow.toFlow(ReactorFlow.toMono(tokens.findByHash(TokenSecrets.hash(presented)))
            .switchIfEmpty(Mono.error(RefreshRefusedException::new))
            .flatMap(this::rotateOrRevoke));
    }

    /**
     * Ends the session the presented token belongs to.
     *
     * @param  presented the refresh token as the client holds it.
     * @return           a publisher completing whether or not the token was live.
     */
    public Flow.Publisher<Void> end(final String presented) {

        if (presented.isEmpty() || presented.length() > MAX_PRESENTED_LENGTH) {

            return ReactorFlow.toFlow(Mono.empty());
        }
        return ReactorFlow.toFlow(ReactorFlow.toMono(tokens.findByHash(TokenSecrets.hash(presented)))
            .flatMap(token -> ReactorFlow.toMono(tokens.revokeFamily(token.familyId()))
                .then(Mono.fromRunnable(() -> events.publish(AccountEventType.FAMILY_REVOKED, token.accountId()))))
            .then());
    }

    /**
     * Ends every session of an account.
     *
     * <p>
     * Moves the session generation, so every access token issued so far stops matching, and revokes every refresh
     * token, so none can buy another. The cached generation is forgotten in the same step: without it the old tokens
     * would work until the cache expired. The failure counter is cleared too, so the person this is done for is not
     * left locked out of the sign-in it forces on them.
     * </p>
     *
     * @param  accountId the account.
     * @return           a publisher completing once every session has ended.
     */
    public Flow.Publisher<Void> endAll(final UUID accountId) {

        return ReactorFlow.toFlow(ReactorFlow.toMono(states.advanceVersion(accountId))
            .then(ReactorFlow.toMono(tokens.revokeAllOf(accountId)))
            .then(Mono.fromRunnable(() -> {

                generations.forget(accountId);
                events.publish(AccountEventType.SESSIONS_ENDED, accountId);
            })));
    }

    private Mono<TokenResponse> openFamily(final Account account) {

        return openFamily(account, clock.instant());
    }

    private Mono<TokenResponse> openFamily(final Account account, final @Nullable Instant authenticatedAt) {

        final UUID familyId = UUID.randomUUID();
        final Instant now = clock.instant();
        final Instant familyEnd = now.plus(settings.refreshFamilyLifetime());
        final Mono<Void> record;

        if (authenticatedAt == null) {

            record = Mono.empty();
        } else {

            record = ReactorFlow.toMono(sessions.begin(familyId, account.id(), authenticatedAt)).then();
        }
        return record.then(issue(account, familyId, authenticatedAt, familyEnd));
    }

    private Mono<TokenResponse> rotateOrRevoke(final StoredRefreshToken stored) {

        final Instant now = clock.instant();

        if (stored.rotatedAt() != null) {

            return ReactorFlow.toMono(tokens.revokeFamily(stored.familyId()))
                .then(Mono
                    .fromRunnable(() -> events.publish(AccountEventType.REFRESH_REUSE_DETECTED, stored.accountId())))
                .then(Mono.error(new RefreshRefusedException()));
        }

        if (!stored.isUsableAt(now)) {

            return Mono.error(new RefreshRefusedException());
        }
        return ReactorFlow.toMono(directory.findById(stored.accountId()))
            .filter(account -> account.status() == AccountStatus.ACTIVE)
            .switchIfEmpty(Mono.error(RefreshRefusedException::new))
            .flatMap(account -> ReactorFlow.toMono(tokens.claim(stored.tokenHash(), now))
                .filter(Boolean::booleanValue)
                .switchIfEmpty(Mono.error(RefreshRefusedException::new))
                .then(continueFamily(account, stored)));
    }

    private Mono<TokenResponse> continueFamily(final Account account, final StoredRefreshToken stored) {

        return ReactorFlow.toMono(sessions.authenticatedAt(stored.familyId()))
            .map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMap(authenticatedAt -> issue(account, stored.familyId(), authenticatedAt.orElse(null),
                stored.familyExpiresAt()))
            .doOnSuccess(pair -> events.publish(AccountEventType.REFRESHED, account.id()));
    }

    private Mono<TokenResponse> issue(
        final Account account, final UUID familyId, final @Nullable Instant authenticatedAt, final Instant familyEnd) {

        final Instant now = clock.instant();
        final Instant idleEnd = now.plus(settings.refreshIdleLifetime());
        final Instant expiresAt = Collections.min(List.of(idleEnd, familyEnd));
        final String secret = TokenSecrets.generate();
        final StoredRefreshToken stored = new StoredRefreshToken(account.id(), familyId, TokenSecrets.hash(secret),
            expiresAt, familyEnd, null, false);

        return ReactorFlow.toMono(tokens.save(stored))
            .then(ReactorFlow.toMono(states.current(account.id())).map(SignInState::tokenVersion))
            .map(version -> new TokenResponse(issuer.accessToken(account, familyId, version, authenticatedAt), secret,
                settings.accessLifetime().toSeconds()));
    }
}
