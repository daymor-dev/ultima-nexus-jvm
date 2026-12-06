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

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimePurpose;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokenRefusedException;
import dev.daymor.ultimanexus.jvm.application.contract.account.OneTimeTokens;
import dev.daymor.ultimanexus.jvm.application.contract.account.StoredOneTimeToken;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Issues and redeems the one-time codes of the verification, reset and change flows.
 *
 * <p>
 * A code is 256 random bits; the store keeps their SHA-256, so a copy of the table redeems nothing. It is bound to
 * one purpose and one account, works for a short time (never longer than {@link OneTimeSettings#MAXIMUM} for the
 * module's own purposes), and is
 * redeemed by one conditional statement: of two requests presenting it, one wins. Issuing a code consumes the
 * earlier unused codes of that account and purpose, so only the latest mail works.
 * </p>
 *
 * <p>
 * An application may issue codes of its own purposes with {@link #issue(UUID, String, Duration, String)}.
 * </p>
 *
 * {@snippet :
 *
 * IssuedCode issued = Publishers.await(service.issue(accountId, "UNSUBSCRIBE", Duration.ofHours(1), null));
 * }
 *
 * @author Malcolm Rozé
 * @see    OneTimeTokens
 * @since  0.9.0
 */
public final class OneTimeTokenService {

    /** The longest code a caller may present; anything longer cannot be one of ours. */
    private static final int MAX_PRESENTED_LENGTH = 256;

    /** The store. */
    private final OneTimeTokens tokens;

    /** The lifetimes. */
    private final OneTimeSettings settings;

    /** The clock. */
    private final Clock clock;

    /**
     * Creates the service.
     *
     * @param tokens   the store of codes.
     * @param settings the lifetimes.
     * @param clock    the clock.
     */
    public OneTimeTokenService(final OneTimeTokens tokens, final OneTimeSettings settings, final Clock clock) {

        this.tokens = Objects.requireNonNull(tokens, "tokens");
        this.settings = Objects.requireNonNull(settings, "settings");
        this.clock = Objects.requireNonNull(clock, "clock");
    }

    /**
     * Issues a code of an application's own purpose.
     *
     * {@snippet :
     *
     * Flow.Publisher<IssuedCode> issued = service.issue(accountId, "UNSUBSCRIBE", Duration.ofHours(1), null);
     * }
     *
     * @param  accountId the account.
     * @param  purpose   the purpose, a name that no other flow uses.
     * @param  validFor  how long it works; at most the application maximum of the {@link OneTimeSettings} (24 hours
     *                   unless the operator raises it, never above {@link OneTimeSettings#APPLICATION_HARD_CAP}),
     *                   and at most {@link OneTimeSettings#MAXIMUM} for a purpose of the module itself.
     * @param  email     the address the code is bound to, or {@code null}.
     * @return           a publisher emitting the code to send.
     */
    public Flow.Publisher<IssuedCode> issue(
        final UUID accountId, final String purpose, final Duration validFor, final @Nullable String email) {

        return ReactorFlow.toFlow(issueUntil(accountId, purpose, validFor, email));
    }

    /**
     * Redeems a code of an application's own purpose for an account.
     *
     * {@snippet :
     *
     * Flow.Publisher<StoredOneTimeToken> redeemed = service.redeem(presented, "UNSUBSCRIBE", accountId);
     * }
     *
     * @param  presented the code as the caller typed it.
     * @param  purpose   the purpose it must have been issued for.
     * @param  accountId the account it must have been issued for, or {@code null} for any.
     * @return           a publisher emitting the redeemed code, or failing with {@link OneTimeTokenRefusedException}.
     */
    public Flow.Publisher<StoredOneTimeToken> redeem(
        final String presented, final String purpose, final @Nullable UUID accountId) {

        return ReactorFlow.toFlow(peek(presented, purpose, accountId).flatMap(this::claim));
    }

    Mono<IssuedCode>
        issueUntil(final UUID accountId, final String purpose, final Duration validFor, final @Nullable String email) {

        final Duration longest = settings.maximumFor(purpose);

        if (validFor.compareTo(longest) > 0 || validFor.isZero() || validFor.isNegative()) {

            return Mono.error(new IllegalArgumentException(
                "A one-time code must work for longer than zero and at most " + longest + "."));
        }
        final Instant now = clock.instant();
        final String secret = TokenSecrets.generate();
        final StoredOneTimeToken stored = new StoredOneTimeToken(accountId, purpose, TokenSecrets.hash(secret),
            now.plus(validFor), null, email, now);

        return ReactorFlow.toMono(tokens.supersede(accountId, purpose, now))
            .then(Lazily.mono(() -> tokens.save(stored)))
            .thenReturn(new IssuedCode(secret, validFor));
    }

    Mono<IssuedCode> issueOf(final UUID accountId, final OneTimePurpose purpose, final @Nullable String email) {

        return issueUntil(accountId, purpose.name(), settings.lifetimeOf(purpose), email);
    }

    Mono<IssuedCode>
        issueUnlessRecent(final UUID accountId, final OneTimePurpose purpose, final @Nullable String email) {

        final Instant earliest = clock.instant().minus(settings.resendInterval());

        return ReactorFlow.toMono(tokens.latestIssuedAt(accountId, purpose.name()))
            .filter(latest -> latest.isAfter(earliest))
            .map(recent -> Boolean.TRUE)
            .defaultIfEmpty(Boolean.FALSE)
            .flatMap(tooSoon -> {

                if (tooSoon) {

                    return Mono.empty();
                }
                return issueOf(accountId, purpose, email);
            });
    }

    Mono<StoredOneTimeToken> peek(final String presented, final String purpose, final @Nullable UUID accountId) {

        final String code = presented.strip();

        if (code.isEmpty() || code.length() > MAX_PRESENTED_LENGTH) {

            return Mono.error(new OneTimeTokenRefusedException());
        }
        final Instant now = clock.instant();

        return ReactorFlow.toMono(tokens.findByHash(TokenSecrets.hash(code)))
            .filter(stored -> stored.isRedeemableFor(purpose, now) && belongsTo(stored, accountId))
            .switchIfEmpty(Mono.error(OneTimeTokenRefusedException::new));
    }

    Mono<StoredOneTimeToken> claim(final StoredOneTimeToken stored) {

        return ReactorFlow.toMono(tokens.claim(stored.tokenHash(), stored.purpose(), clock.instant()))
            .filter(Boolean::booleanValue)
            .switchIfEmpty(Mono.error(OneTimeTokenRefusedException::new))
            .thenReturn(stored);
    }

    Mono<Void> supersede(final UUID accountId, final OneTimePurpose purpose) {

        return Lazily.mono(() -> tokens.supersede(accountId, purpose.name(), clock.instant()));
    }

    Mono<Void> deleteAllOf(final UUID accountId) {

        return Lazily.mono(() -> tokens.deleteAllOf(accountId));
    }

    Mono<Boolean> confirmationPending(final UUID accountId, final OneTimePurpose purpose) {

        final Instant now = clock.instant();

        return ReactorFlow.toMono(tokens.latestIssuedAt(accountId, purpose.name()))
            .map(latest -> latest.plus(settings.lifetimeOf(purpose)).isAfter(now))
            .defaultIfEmpty(Boolean.FALSE);
    }

    Mono<StoredOneTimeToken> open(final UUID accountId, final OneTimePurpose purpose) {

        return ReactorFlow.toMono(tokens.findOpen(accountId, purpose.name(), clock.instant()));
    }

    Duration lifetimeOf(final OneTimePurpose purpose) {

        return settings.lifetimeOf(purpose);
    }

    private static boolean belongsTo(final StoredOneTimeToken stored, final @Nullable UUID accountId) {

        return accountId == null || stored.accountId().equals(accountId);
    }
}
