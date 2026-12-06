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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import java.time.Clock;
import java.time.Duration;
import java.util.Objects;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

/**
 * Builds the RFC 9457 problem details a web stack answers a refused AI call with.
 *
 * <p>
 * Shared by the servlet and the reactive exception handlers. Both refusals answer {@code 503 Service Unavailable}
 * with a stable machine-readable {@code code} property: {@code ai_quota_exhausted} (retryable; the problem carries
 * {@code resumeAt} and the handler adds {@code Retry-After}) and {@code ai_unavailable} (no model is configured).
 * The body names no model and no limit.
 * </p>
 *
 * {@snippet :
 *
 * ProblemDetail problem = AiRefusalProblems.quotaExhausted(refusal);
 *
 * long seconds = AiRefusalProblems.retryAfterSeconds(refusal, Clock.systemUTC());
 * }
 *
 * @author Malcolm Rozé
 * @see    QuotaExhausted
 * @see    AiUnavailable
 * @since  0.9.0
 */
public final class AiRefusalProblems {

    /** The {@code code} property of a spent quota. */
    public static final String QUOTA_EXHAUSTED_CODE = "ai_quota_exhausted";

    /** The {@code code} property of an AI call no model can serve. */
    public static final String UNAVAILABLE_CODE = "ai_unavailable";

    /** The {@code code} property of a provider that is overloaded or down. */
    public static final String PROVIDER_UNAVAILABLE_CODE = AiClientException.PROVIDER_UNAVAILABLE_CODE;

    /** The {@code code} property of a provider that refused the call because a limit is used up. */
    public static final String RATE_LIMITED_CODE = AiClientException.RATE_LIMITED_CODE;

    /** The {@code code} property of any other failure on the provider's side. */
    public static final String UPSTREAM_ERROR_CODE = AiClientException.UPSTREAM_ERROR_CODE;

    /** The wait advised when a provider that is down gave no hint, in seconds. */
    public static final long OUTAGE_WAIT_SECONDS = 30L;

    /** The wait advised when a provider that rate limits gave no hint, in seconds. */
    public static final long LIMIT_WAIT_SECONDS = 60L;

    /** The property naming the instant calls resume. */
    public static final String RESUME_AT_PROPERTY = "resumeAt";

    /** The property carrying the stable machine-readable code. */
    private static final String CODE_PROPERTY = "code";

    private AiRefusalProblems() {

        // Not instantiable
    }

    /**
     * The problem answering a spent quota.
     *
     * {@snippet :
     *
     * ProblemDetail problem = AiRefusalProblems.quotaExhausted(refusal);
     * }
     *
     * @param  refusal the refusal.
     * @return         the {@code 503} problem with {@code code} and {@code resumeAt} properties.
     */
    public static ProblemDetail quotaExhausted(final QuotaExhausted refusal) {

        final ProblemDetail problem
            = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE, "The free AI quota is used up for now.");
        problem.setTitle("The AI quota is spent");
        problem.setProperty(CODE_PROPERTY, QUOTA_EXHAUSTED_CODE);
        problem.setProperty(RESUME_AT_PROPERTY, refusal.resumeAt().toString());

        return problem;
    }

    /**
     * The problem answering a call no model can serve.
     *
     * {@snippet :
     *
     * ProblemDetail problem = AiRefusalProblems.unavailable();
     * }
     *
     * @return the {@code 503} problem with a {@code code} property.
     */
    public static ProblemDetail unavailable() {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
            "No AI model is available on this server for this request.");
        problem.setTitle("AI is unavailable");
        problem.setProperty(CODE_PROPERTY, UNAVAILABLE_CODE);

        return problem;
    }

    /**
     * The whole seconds until a refused call may be retried, at least one.
     *
     * {@snippet :
     *
     * long seconds = AiRefusalProblems.retryAfterSeconds(refusal, Clock.systemUTC());
     * }
     *
     * @param  refusal the refusal.
     * @param  clock   the clock the wait is measured against.
     * @return         the value of the {@code Retry-After} header.
     */
    public static long retryAfterSeconds(final QuotaExhausted refusal, final Clock clock) {

        return Math.max(1L, Duration.between(clock.instant(), refusal.resumeAt()).toSeconds());
    }

    /**
     * The whole seconds a caller is advised to wait before retrying a failed provider call, at least one: the
     * provider's own hint when it gave one, else a default for the kind of failure.
     *
     * {@snippet :
     *
     * long seconds = AiRefusalProblems.retryAfterSeconds(failure);
     * }
     *
     * @param  failure the typed failure.
     * @return         the value of the {@code Retry-After} header.
     */
    public static long retryAfterSeconds(final AiClientException failure) {

        final long fallback;

        if (failure.isRateLimited()) {

            fallback = LIMIT_WAIT_SECONDS;
        } else {

            fallback = OUTAGE_WAIT_SECONDS;
        }
        return Math.max(1L, failure.retryAfter().map(Duration::toSeconds).orElse(fallback));
    }

    /**
     * The problem answering a failure of the AI provider: {@code 503} when it is overloaded or down, {@code 429} when
     * it rate limits, {@code 502} for any other failure on its side. The body names no model, no provider and none of
     * the provider's words; those go to the log.
     *
     * {@snippet :
     *
     * ProblemDetail problem = AiRefusalProblems.providerFailure(failure);
     * }
     *
     * @param  failure the typed failure the AI client raised.
     * @return         the problem with the {@code code} property of the failure.
     */
    public static ProblemDetail providerFailure(final AiClientException failure) {

        Objects.requireNonNull(failure, "failure");
        final ProblemDetail problem;

        if (failure.isRateLimited()) {

            problem = ProblemDetail.forStatusAndDetail(HttpStatus.TOO_MANY_REQUESTS,
                "The AI provider is limiting requests for now. Try again shortly.");
            problem.setTitle("The AI provider is limiting requests");
        } else if (failure.isUnavailable()) {

            problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
                "The AI provider is overloaded or unavailable. Try again shortly.");
            problem.setTitle("The AI provider is unavailable");
        } else {

            problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY,
                "The AI provider could not complete the request.");
            problem.setTitle("The AI provider failed");
        }
        problem.setProperty(CODE_PROPERTY, failure.failureCode());

        return problem;
    }
}
