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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Flow;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.jspecify.annotations.Nullable;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;

import dev.daymor.ultimanexus.jvm.application.contract.security.TokenClaimCheck;

/**
 * Applies the application's own {@link TokenClaimCheck}s to a decoded token.
 *
 * <p>
 * Composed into the decoder the framework already registers rather than asked for
 * separately, so a contributed check cannot be declared and then not consulted —
 * which is the failure the checks exist to prevent, one level up: a version claim
 * written into every token and compared by nothing revokes nothing.
 * </p>
 *
 * <p>
 * Subscribed through {@link Flow} alone, with no Reactor type named, because this
 * validator is installed on both decoders and the servlet stack has no Reactor on
 * its classpath — naming one here would make the servlet decoder fail to load
 * rather than fail to validate, which is the worse of the two.
 * </p>
 *
 * <p>
 * The validator interface is synchronous and the checks are not, because the
 * answer ordinarily needs a lookup. The subscription is therefore awaited here,
 * with a bound: a check that hangs must fail the request rather than hold a thread
 * indefinitely. Every check is expected to answer from a cache — the claim exists
 * precisely to avoid a per-request query — so the bound is generous relative to a
 * cache hit and short relative to a request timeout.
 * </p>
 *
 * {@snippet :
 *
 * OAuth2TokenValidator<Jwt> validator = new ClaimCheckValidator(checks);
 * }
 *
 * @author Malcolm Rozé
 * @see    TokenClaimCheck
 * @since  0.9.0
 */
final class ClaimCheckValidator implements OAuth2TokenValidator<Jwt> {

    /** The error code a refused token carries, per RFC 6750. */
    private static final String INVALID_TOKEN = "invalid_token";

    /** How many seconds a check may take before the token is refused. */
    private static final long CHECK_TIMEOUT_SECONDS = 2L;

    /** The application's contributed checks, in bean order. */
    private final List<TokenClaimCheck> checks;

    /**
     * Creates the validator.
     *
     * @param contributed The application's contributed checks.
     */
    ClaimCheckValidator(final List<TokenClaimCheck> contributed) {

        this.checks = List.copyOf(contributed);
    }

    @Override
    public OAuth2TokenValidatorResult validate(final Jwt token) {

        for (final TokenClaimCheck check: checks) {

            if (!accepted(check, token)) {

                return refusal(check);
            }
        }
        return OAuth2TokenValidatorResult.success();
    }

    private static OAuth2TokenValidatorResult refusal(final TokenClaimCheck check) {

        return OAuth2TokenValidatorResult.failure(new OAuth2Error(INVALID_TOKEN, check.refusalDescription(), null));
    }

    // An empty completion, a timeout and a failure are all refusals: "I could not tell" and "it is
    // fine" are the two outcomes a revocation check may never confuse.
    private static boolean accepted(final TokenClaimCheck check, final Jwt token) {

        final CompletableFuture<Boolean> answer = new CompletableFuture<>();
        check.accepts(token.getClaims()).subscribe(new FirstValue(answer));

        try {

            return Boolean.TRUE.equals(answer.get(CHECK_TIMEOUT_SECONDS, TimeUnit.SECONDS));
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
            return false;
        } catch (final ExecutionException | TimeoutException refused) {

            return false;
        }
    }

    /**
     * Completes with the publisher's first value, or {@code false} when it has
     * none.
     *
     * <p>
     * Requests exactly one item and cancels: a check answers once, and holding the
     * subscription open past the answer would keep whatever produced it alive for
     * no reason.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class FirstValue implements Flow.Subscriber<Boolean> {

        /** The future the first value completes. */
        private final CompletableFuture<Boolean> answer;

        /**
         * The subscription, cancelled as soon as one value has arrived.
         *
         * <p>
         * Nullable because {@code onSubscribe} is where it arrives, and a publisher
         * that calls {@code onNext} first is misbehaving rather than impossible —
         * and this runs on the authentication path, where the answer must be a
         * refusal rather than a {@code NullPointerException}.
         * </p>
         */
        private Flow.@Nullable Subscription subscription;

        FirstValue(final CompletableFuture<Boolean> target) {

            this.answer = target;
        }

        @Override
        public void onSubscribe(final Flow.Subscription incoming) {

            this.subscription = incoming;
            incoming.request(1L);
        }

        @Override
        public void onNext(final Boolean value) {

            answer.complete(value);
            final Flow.Subscription held = subscription;

            if (held != null) {

                held.cancel();
            }
        }

        @Override
        public void onError(final Throwable failure) {

            answer.complete(Boolean.FALSE);
        }

        @Override
        public void onComplete() {

            answer.complete(Boolean.FALSE);
        }
    }
}
