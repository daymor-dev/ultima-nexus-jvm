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

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.Ticker;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.Account;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountDirectory;
import dev.daymor.ultimanexus.jvm.application.contract.account.AccountStatus;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInState;
import dev.daymor.ultimanexus.jvm.application.contract.account.SignInStates;
import dev.daymor.ultimanexus.jvm.application.contract.security.TokenClaimCheck;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Refuses an access token whose session generation has been superseded, or whose account may no longer sign in.
 *
 * <p>
 * A {@code ver} claim written into every token and compared by nothing revokes nothing. This check compares it on
 * every request: sign-out-everywhere, a password reset and a password change move the account's generation, and an
 * access token issued before stops being accepted.
 * </p>
 *
 * <p>
 * The generation is cached per account for {@link AccountSettings#claimCacheTtl()}, because the claim exists so
 * that an authenticated request costs no query. The cache bounds the revocation delay to that window instead of the
 * token's lifetime; with several instances the window is the time-to-live, and on the instance that ended the
 * session {@link #forget} closes it at once. The cache is bounded in size.
 * </p>
 *
 * <p>
 * The subject is the account's identifier, never its username, so a token issued before a rename can never resolve
 * to the account that took the old name. A token this module did not issue, without a numeric {@code ver} or a
 * subject that is not an identifier, is refused.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * TokenClaimCheck sessionGeneration(AccountDirectory directory, SignInStates states, AccountSettings settings) {
 *
 *     return new SessionGenerationCheck(directory, states, settings);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SessionGenerationCheck implements TokenClaimCheck {

    /** The claim naming the account. */
    private static final String SUBJECT_CLAIM = "sub";

    /** The generation no issued token carries, answered for an account that is gone or switched off. */
    private static final long NO_GENERATION = -1L;

    /** How many accounts are remembered, so the cache cannot grow without bound. */
    private static final long MAXIMUM_ACCOUNTS = 10_000L;

    /** Finds the account. */
    private final AccountDirectory directory;

    /** Gives the session generation. */
    private final SignInStates states;

    /** The generations read recently, by account. */
    private final Cache<UUID, Long> generations;

    /**
     * Creates the check.
     *
     * @param directory finds the account.
     * @param states    gives the session generation.
     * @param settings  gives the time-to-live of a read generation.
     */
    public SessionGenerationCheck(
        final AccountDirectory directory, final SignInStates states, final AccountSettings settings) {

        this(directory, states, settings, Ticker.systemTicker());
    }

    /**
     * Creates the check with a clock of its own for the cache, so a test can move time.
     *
     * @param directory finds the account.
     * @param states    gives the session generation.
     * @param settings  gives the time-to-live of a read generation.
     * @param ticker    the clock of the cache.
     */
    SessionGenerationCheck(
        final AccountDirectory directory, final SignInStates states, final AccountSettings settings,
        final Ticker ticker) {

        this.directory = Objects.requireNonNull(directory, "directory");
        this.states = Objects.requireNonNull(states, "states");
        this.generations = Caffeine.newBuilder()
            .maximumSize(MAXIMUM_ACCOUNTS)
            .expireAfterWrite(settings.claimCacheTtl())
            .ticker(ticker)
            .executor(Runnable::run)
            .build();
    }

    @Override
    public Flow.Publisher<Boolean> accepts(final Map<String, Object> claims) {

        final UUID accountId = accountIdOf(claims.get(SUBJECT_CLAIM));

        if (accountId == null || !(claims.get(TokenIssuer.VERSION_CLAIM) instanceof final Number presented)) {

            return ReactorFlow.toFlow(Mono.just(Boolean.FALSE));
        }
        return ReactorFlow.toFlow(currentGeneration(accountId).map(current -> current == presented.longValue()));
    }

    @Override
    public String refusalDescription() {

        return "The session this token belongs to has ended.";
    }

    /**
     * Drops what is remembered about an account, so its next token is judged against the stored generation.
     *
     * {@snippet :
     *
     * check.forget(accountId);
     * }
     *
     * @param accountId the account whose sessions just ended.
     */
    public void forget(final UUID accountId) {

        generations.invalidate(accountId);
    }

    private Mono<Long> currentGeneration(final UUID accountId) {

        final Long held = generations.getIfPresent(accountId);

        if (held != null) {

            return Mono.just(held);
        }
        return ReactorFlow.toMono(directory.findById(accountId))
            .filter(SessionGenerationCheck::mayAuthenticate)
            .flatMap(account -> ReactorFlow.toMono(states.current(accountId)).map(SignInState::tokenVersion))
            .defaultIfEmpty(NO_GENERATION)
            .doOnNext(generation -> generations.put(accountId, generation));
    }

    private static boolean mayAuthenticate(final Account account) {

        return account.status() == AccountStatus.ACTIVE;
    }

    private static @Nullable UUID accountIdOf(final @Nullable Object subject) {

        if (!(subject instanceof final String named)) {

            return null;
        }

        try {

            return UUID.fromString(named);
        } catch (final IllegalArgumentException notAnIdentifier) {

            return null;
        }
    }
}
