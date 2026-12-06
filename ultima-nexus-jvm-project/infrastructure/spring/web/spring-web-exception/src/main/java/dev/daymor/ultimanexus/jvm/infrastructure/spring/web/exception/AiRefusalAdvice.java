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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUnavailable;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

/**
 * Answers a refused AI call with {@code 503} on the servlet and the reactive stack alike.
 *
 * <p>
 * Ordered first so the catch-all handler of the global exception handler does not turn the refusal into a
 * {@code 500}. A spent quota carries {@code Retry-After} and a {@code resumeAt} property; see
 * {@link AiRefusalProblems}.
 * </p>
 *
 * <p>
 * A failure of the AI provider itself ({@link AiClientException}) never answers {@code 500}: an overloaded or
 * unavailable provider answers {@code 503}, a rate limit {@code 429}, any other provider error {@code 502}; the first
 * two carry {@code Retry-After}. It is logged once at {@code WARN} with the provider's sanitized sentence and no
 * stack.
 * </p>
 *
 * {@snippet :
 *
 * ResponseEntity<ProblemDetail> answer = new AiRefusalAdvice(Clock.systemUTC()).quotaExhausted(refusal);
 * }
 *
 * @author Malcolm Rozé
 * @see    AiRefusalProblems
 * @since  0.9.0
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class AiRefusalAdvice {

    /** Reports a provider failure without its stack. */
    private static final Logger LOGGER = LoggerFactory.getLogger(AiRefusalAdvice.class);

    /** The clock the retry wait is measured against. */
    private final Clock clock;

    /**
     * Creates the advice.
     *
     * @param timeSource the clock the retry wait is measured against.
     */
    public AiRefusalAdvice(final Clock timeSource) {

        this.clock = timeSource;
    }

    /**
     * Maps a spent AI quota to {@code 503} with {@code Retry-After}.
     *
     * {@snippet :
     *
     * ResponseEntity<ProblemDetail> answer = advice.quotaExhausted(refusal);
     * }
     *
     * @param  refusal the refusal a governed AI port raised.
     * @return         the {@code 503} answer with the {@code ai_quota_exhausted} problem.
     */
    @ExceptionHandler(QuotaExhausted.class)
    public ResponseEntity<ProblemDetail> quotaExhausted(final QuotaExhausted refusal) {

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .header(HttpHeaders.RETRY_AFTER, Long.toString(AiRefusalProblems.retryAfterSeconds(refusal, clock)))
            .body(AiRefusalProblems.quotaExhausted(refusal));
    }

    /**
     * Maps an AI call no model can serve to {@code 503}.
     *
     * {@snippet :
     *
     * ResponseEntity<ProblemDetail> answer = advice.unavailable(refusal);
     * }
     *
     * @param  refusal the refusal a governed AI port raised.
     * @return         the {@code 503} answer with the {@code ai_unavailable} problem.
     */
    @ExceptionHandler(AiUnavailable.class)
    public ResponseEntity<ProblemDetail> unavailable(final AiUnavailable refusal) {

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(AiRefusalProblems.unavailable());
    }

    /**
     * Maps a failure of the AI provider to {@code 503}, {@code 429} or {@code 502}, never {@code 500}.
     *
     * {@snippet :
     *
     * ResponseEntity<ProblemDetail> answer = advice.providerFailure(failure);
     * }
     *
     * @param  failure the typed failure an AI port raised.
     * @return         the answer with the {@code ai_provider_unavailable}, {@code ai_rate_limited} or
     *                 {@code ai_upstream_error} problem, and {@code Retry-After} when the call may be retried.
     */
    @ExceptionHandler(AiClientException.class)
    public ResponseEntity<ProblemDetail> providerFailure(final AiClientException failure) {

        if (LOGGER.isWarnEnabled()) {

            LOGGER.warn("The AI provider failed ({}, status {}): {}", failure.failureCode(), failure.status(),
                failure.detail());
        }
        final ProblemDetail problem = AiRefusalProblems.providerFailure(failure);
        final ResponseEntity.BodyBuilder answer = ResponseEntity.status(problem.getStatus());

        if (failure.isRateLimited() || failure.isUnavailable()) {

            answer.header(HttpHeaders.RETRY_AFTER, Long.toString(AiRefusalProblems.retryAfterSeconds(failure)));
        }
        return answer.body(problem);
    }
}
