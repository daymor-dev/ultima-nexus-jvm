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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.spring;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiProviderUnavailableException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiRateLimitedException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUpstreamErrorException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how a provider failure is turned into the neutral exception.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ProviderFailureTest {

    /** The neutral message. */
    private static final String FAILED = "failed";

    /** A server-side status. */
    private static final int UNAVAILABLE = 503;

    /** A refused request. */
    private static final int BAD_REQUEST = 400;

    /** The quota status. */
    private static final int QUOTA = 429;

    /** The retry delay in the quota body, in seconds. */
    private static final int DELAY_SECONDS = 34;

    /** The fractional retry hint in milliseconds. */
    private static final int HINT_MILLIS = 4500;

    @Test
    void shouldReadStatusFromCodeAccessorInCauseChain() {

        final RuntimeException wrapped
            = new IllegalStateException("retries exhausted", new CodedException(UNAVAILABLE, "unavailable"));

        final AiClientException failure = ProviderFailure.translate(FAILED, wrapped);

        assertThat(failure.status()).isEqualTo(UNAVAILABLE);
        assertThat(failure.isRateLimited()).isFalse();
        assertThat(failure.getCause()).isSameAs(wrapped);
    }

    @Test
    void shouldReadRetryDelayFromProviderBody() {

        final RuntimeException quota = new CodedException(QUOTA,
            "{\"error\":{\"code\":429,\"status\":\"RESOURCE_EXHAUSTED\",\"details\":[{\"retryDelay\": \"34s\"}]}}");

        final AiClientException failure = ProviderFailure.translate(FAILED, quota);

        assertThat(failure.isRateLimited()).isTrue();
        assertThat(failure.retryAfter()).contains(Duration.ofSeconds(DELAY_SECONDS));
    }

    @Test
    void shouldReadFractionalRetryInHint() {

        final AiClientException failure
            = ProviderFailure.translate(FAILED, new IllegalStateException("Quota exceeded. Please retry in 4.5s."));

        assertThat(failure.retryAfter()).contains(Duration.ofMillis(HINT_MILLIS));
    }

    @Test
    void shouldRecogniseQuotaRefusalFromMessageWhenNoStatusAccessor() {

        final AiClientException failure
            = ProviderFailure.translate(FAILED, new IllegalStateException("HTTP 429 - Too Many Requests"));

        assertThat(failure.isRateLimited()).isTrue();
        assertThat(failure.retryAfter()).isEmpty();
    }

    @Test
    void shouldLeaveStatusUnknownForPlainFailure() {

        final AiClientException failure = ProviderFailure.translate(FAILED, new IllegalStateException("boom"));

        assertThat(failure.status()).isEqualTo(AiClientException.UNKNOWN_STATUS);
        assertThat(failure.retryAfter()).isEmpty();
    }

    @Test
    void shouldTypeAnOverloadedModelAsUnavailableWithoutLeakingTheVendorType() {

        final RuntimeException vendor
            = new CodedException(UNAVAILABLE, "503 . This model is currently experiencing high demand.");

        final AiClientException failure = ProviderFailure.translate(FAILED, new IllegalStateException("call", vendor));

        assertThat(failure).isInstanceOf(AiProviderUnavailableException.class);
        assertThat(failure.failureCode()).isEqualTo(AiClientException.PROVIDER_UNAVAILABLE_CODE);
        assertThat(failure.detail()).contains("high demand");
    }

    @Test
    void shouldTypeRateLimitsAndUpstreamErrors() {

        assertThat(ProviderFailure.translate(FAILED, new CodedException(QUOTA, "slow down")))
            .isInstanceOf(AiRateLimitedException.class);
        assertThat(ProviderFailure.translate(FAILED, new CodedException(BAD_REQUEST, "bad")))
            .isInstanceOf(AiUpstreamErrorException.class);
    }

    @Test
    void shouldRecogniseAnOutageFromTheMessageWhenNoStatusAccessor() {

        final AiClientException failure = ProviderFailure.translate(FAILED,
            new IllegalStateException("The model is overloaded. Please try again later."));

        assertThat(failure).isInstanceOf(AiProviderUnavailableException.class);
        assertThat(failure.status()).isEqualTo(UNAVAILABLE);
    }

    /** A provider exception exposing its status the way the Google GenAI SDK does. */
    private static final class CodedException extends RuntimeException {

        /** Serialization version. */
        private static final long serialVersionUID = 1L;

        /** The HTTP status. */
        private final int status;

        CodedException(final int code, final String message) {

            super(message);
            this.status = code;
        }

        public int code() {

            return status;
        }
    }
}
