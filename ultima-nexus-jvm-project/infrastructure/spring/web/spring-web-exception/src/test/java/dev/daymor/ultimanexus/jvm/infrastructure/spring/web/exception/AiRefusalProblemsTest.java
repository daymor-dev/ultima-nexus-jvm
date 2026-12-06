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
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.QuotaExhausted;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AiRefusalProblems}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AiRefusalProblemsTest {

    /** Seconds until the quota resumes. */
    private static final long WAIT = 90L;

    /** Seconds the resume instant is in the past. */
    private static final long PAST = 5L;

    /** The reason of every refusal. */
    private static final String SPENT = "spent";

    /** The neutral message. */
    private static final String FAILED = "completion failed";

    /** An overload status. */
    private static final int OVERLOADED = 503;

    /** A refused-request status. */
    private static final int BAD_REQUEST = 400;

    /** The provider's sentence. */
    private static final String HIGH_DEMAND = "This model is currently experiencing high demand.";

    /** The code property name. */
    private static final String CODE = "code";

    /** The instant the clock is fixed at. */
    private static final Instant NOW = Instant.parse("2026-10-12T10:00:00Z");

    /** The fixed clock. */
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);

    @Test
    void shouldAnswer503WithCodeAndResumeAtWhenQuotaIsSpent() {

        final Instant resume = NOW.plusSeconds(WAIT);

        final ProblemDetail problem = AiRefusalProblems.quotaExhausted(new QuotaExhausted(SPENT, resume));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(problem.getProperties()).containsEntry(CODE, "ai_quota_exhausted")
            .containsEntry("resumeAt", resume.toString());
    }

    @Test
    void shouldAnswer503WithUnavailableCodeWhenNoModelCanServe() {

        final ProblemDetail problem = AiRefusalProblems.unavailable();

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(problem.getProperties()).containsEntry(CODE, "ai_unavailable");
    }

    @Test
    void shouldCountWholeSecondsUntilResumeWhenRetryAfterIsRead() {

        assertThat(AiRefusalProblems.retryAfterSeconds(new QuotaExhausted(SPENT, NOW.plusSeconds(WAIT)), CLOCK))
            .isEqualTo(WAIT);
    }

    @Test
    void shouldAnswerAtLeastOneSecondWhenResumeIsAlreadyPast() {

        assertThat(AiRefusalProblems.retryAfterSeconds(new QuotaExhausted(SPENT, NOW.minusSeconds(PAST)), CLOCK))
            .isEqualTo(1L);
    }

    @Test
    void shouldAnswer503WithTheUnavailableCodeWhenTheProviderIsOverloaded() {

        final ProblemDetail problem = AiRefusalProblems
            .providerFailure(AiClientException.of(FAILED, OVERLOADED, null, new IllegalStateException(HIGH_DEMAND)));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE.value());
        assertThat(problem.getProperties()).containsEntry(CODE, "ai_provider_unavailable");
        assertThat(String.valueOf(problem.getDetail())).doesNotContain("high demand");
    }

    @Test
    void shouldAnswer429WithTheRateLimitedCodeWhenTheProviderLimitsRequests() {

        final ProblemDetail problem = AiRefusalProblems.providerFailure(
            AiClientException.of(FAILED, AiClientException.TOO_MANY_REQUESTS, Duration.ofSeconds(WAIT), null));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(problem.getProperties()).containsEntry(CODE, "ai_rate_limited");
    }

    @Test
    void shouldAnswer502WithTheUpstreamCodeForAnyOtherProviderError() {

        final ProblemDetail problem
            = AiRefusalProblems.providerFailure(AiClientException.of(FAILED, BAD_REQUEST, null, null));

        assertThat(problem.getStatus()).isEqualTo(HttpStatus.BAD_GATEWAY.value());
        assertThat(problem.getProperties()).containsEntry(CODE, "ai_upstream_error");
    }

    @Test
    void shouldAdviseTheProviderWaitOrTheDefaultPerKind() {

        assertThat(AiRefusalProblems.retryAfterSeconds(
            AiClientException.of("x", AiClientException.TOO_MANY_REQUESTS, Duration.ofSeconds(WAIT), null)))
            .isEqualTo(WAIT);
        assertThat(AiRefusalProblems.retryAfterSeconds(AiClientException.of("x", OVERLOADED, null, null)))
            .isEqualTo(AiRefusalProblems.OUTAGE_WAIT_SECONDS);
        assertThat(AiRefusalProblems
            .retryAfterSeconds(AiClientException.of("x", AiClientException.TOO_MANY_REQUESTS, null, null)))
            .isEqualTo(AiRefusalProblems.LIMIT_WAIT_SECONDS);
    }
}
