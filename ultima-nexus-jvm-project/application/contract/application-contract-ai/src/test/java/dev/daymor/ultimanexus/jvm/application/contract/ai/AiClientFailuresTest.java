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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the typed provider failures: which status makes which type, the stable codes, and the sanitized
 * detail.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AiClientFailuresTest {

    /** The message of the neutral failure. */
    private static final String MESSAGE = "completion failed";

    /** The statuses that mean an outage. */
    private static final int[] OUTAGES = {
        502, 503, 504, 529
    };

    /** The sentence Gemini answers when it is overloaded. */
    private static final String HIGH_DEMAND = "503 . This model is currently experiencing high demand.";

    /** An HTTP status a provider answered. */
    private static final int OVERLOADED_STATUS = 503;

    /** An HTTP status a provider answered. */
    private static final int REFUSED_STATUS = 400;

    /** A retry wait in seconds. */
    private static final int WAIT_SECONDS = 7;

    @Test
    void shouldTypeAnOutageAsUnavailable() {

        for (final int status: OUTAGES) {

            final AiClientException failure = AiClientException.of(MESSAGE, status, null, null);

            assertThat(failure).isInstanceOf(AiProviderUnavailableException.class);
            assertThat(failure.isUnavailable()).isTrue();
            assertThat(failure.failureCode()).isEqualTo(AiClientException.PROVIDER_UNAVAILABLE_CODE);
        }
    }

    @Test
    void shouldTypeA429AsRateLimitedWithItsHint() {

        final AiClientException failure = AiClientException.of(MESSAGE, AiClientException.TOO_MANY_REQUESTS,
            Duration.ofSeconds(WAIT_SECONDS), null);

        assertThat(failure).isInstanceOf(AiRateLimitedException.class);
        assertThat(failure.isRateLimited()).isTrue();
        assertThat(failure.retryAfter()).contains(Duration.ofSeconds(WAIT_SECONDS));
        assertThat(failure.failureCode()).isEqualTo(AiClientException.RATE_LIMITED_CODE);
    }

    @Test
    void shouldTypeAnyOtherStatusAsUpstreamError() {

        final AiClientException failure = AiClientException.of(MESSAGE, REFUSED_STATUS, null, null);

        assertThat(failure).isInstanceOf(AiUpstreamErrorException.class);
        assertThat(failure.isUnavailable()).isFalse();
        assertThat(failure.failureCode()).isEqualTo(AiClientException.UPSTREAM_ERROR_CODE);
    }

    @Test
    void shouldKeepAnUnknownStatusPlainButCoded() {

        final AiClientException failure = AiClientException.of(MESSAGE, 0, null, null);

        assertThat(failure.getClass()).isEqualTo(AiClientException.class);
        assertThat(failure.failureCode()).isEqualTo(AiClientException.UPSTREAM_ERROR_CODE);
    }

    @Test
    void shouldKeepTheVendorFailureAsCauseAndReadItsDetail() {

        final IllegalStateException vendor = new IllegalStateException(HIGH_DEMAND);

        final AiClientException failure = AiClientException.of(MESSAGE, OVERLOADED_STATUS, null, vendor);

        assertThat(failure.getCause()).isSameAs(vendor);
        assertThat(failure.detail()).isEqualTo(HIGH_DEMAND);
        assertThat(failure.getMessage()).doesNotContain("high demand");
    }

    @Test
    void shouldRemoveSecretsFromTheDetail() {

        final String text = "GET https://host.test/v1/models?key=AIzaSyA1234567890123456789012 failed; token=abc123,"
            + " Authorization: Bearer eyJhbGciOi.abc.def and sk-abcdefghijklmnopqrstuvwx";

        final String clean = AiFailureText.sanitize(text);

        assertThat(clean).doesNotContain("AIza", "abc123", "eyJhbGciOi", "sk-abcdef", "key=");
        assertThat(clean).contains("https://host.test/v1/models");
    }

    @Test
    void shouldCutTheDetailToOneShortLine() {

        final String clean = AiFailureText.sanitize("line one\n" + "x".repeat(AiFailureText.MAX_LENGTH * 2));

        assertThat(clean).hasSizeLessThanOrEqualTo(AiFailureText.MAX_LENGTH).doesNotContain("\n");
        assertThat(AiFailureText.sanitize(null)).isEmpty();
    }
}
