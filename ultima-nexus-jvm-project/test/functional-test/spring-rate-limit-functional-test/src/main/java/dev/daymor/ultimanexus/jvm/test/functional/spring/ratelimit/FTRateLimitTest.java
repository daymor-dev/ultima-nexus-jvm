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

package dev.daymor.ultimanexus.jvm.test.functional.spring.ratelimit;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface verifying the token-bucket rate-limit
 * wire contract on an endpoint whose entity carries
 * {@code @RateLimit}.
 *
 * <p>
 * Provides default tests covering:
 * </p>
 * <ul>
 * <li>a permitted request carries the IETF {@code RateLimit-Limit} /
 * {@code RateLimit-Remaining} / {@code RateLimit-Reset} observability
 * headers so clients can self-pace;</li>
 * <li>once a client exhausts its bucket, the next request is rejected
 * with {@code 429 Too Many Requests}, a {@code Retry-After} header,
 * the same {@code RateLimit-*} headers, and an
 * {@code application/problem+json} (RFC 9457) body.</li>
 * </ul>
 *
 * <p>
 * The suite drives repeated GETs against the rate-limited path until
 * a {@code 429} appears (capped so a misconfiguration fails fast
 * rather than looping forever). The application's showcase entity
 * uses a small steady limit so a handful of requests exhausts the
 * bucket.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyRateLimitFT implements FTRateLimitTest {
 *
 *     @Override
 *     public String getRateLimitedEndpointPath() {
 *
 *         return "/companies";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTRateLimitTest extends FTTestBase {

    /** IETF draft header advertising the bucket capacity. */
    String RATELIMIT_LIMIT_HEADER = "RateLimit-Limit";

    /** IETF draft header advertising the remaining tokens. */
    String RATELIMIT_REMAINING_HEADER = "RateLimit-Remaining";

    /** IETF draft header advertising seconds until the bucket refills. */
    String RATELIMIT_RESET_HEADER = "RateLimit-Reset";

    /** Default request header carrying the client's API key, read by the {@code API_KEY} key strategy. */
    String API_KEY_HEADER = "X-API-Key";

    /** Default request header selecting the client's rate-limit tier. */
    String TIER_HEADER = "X-RateLimit-Tier";

    /**
     * A fixed API key the suite sends on every request. When the
     * showcase entity uses {@code @RateLimit(keyBy = "API_KEY")}, this
     * isolates the suite's deliberately-exhausting traffic into its
     * own bucket, so draining it never poisons the entity's other
     * generated GET tests (which carry no API key and fall back to a
     * separate per-IP bucket). Harmless under any other key strategy.
     */
    String SUITE_API_KEY = "ft-rate-limit-suite";

    /**
     * The tier the suite requests. When the showcase entity declares a
     * matching small {@code probe} tier, the suite exhausts that tiny
     * limit in a few requests while ordinary traffic uses the generous
     * base limit. Harmless when no matching tier is declared — the
     * base limit applies instead.
     */
    String PROBE_TIER = "probe";

    /** Upper bound on probe requests, so a misconfigured limit fails fast. */
    int MAX_PROBE_REQUESTS = 50;

    /**
     * Returns the path of an endpoint whose entity carries
     * {@code @RateLimit}.
     *
     * @return The path of a rate-limited endpoint.
     */
    String getRateLimitedEndpointPath();

    @Test
    @DisplayName("Permitted request carries RateLimit-* observability headers")
    default void shouldEmitObservabilityHeadersOnPermittedRequest() {

        // Act
        final HttpTestResult<byte[]> result = requestClient().get()
            .uri(getRateLimitedEndpointPath())
            .header(API_KEY_HEADER, SUITE_API_KEY)
            .header(TIER_HEADER, PROBE_TIER)
            .exchange()
            .expectBody()
            .returnResult();

        // Assert
        final HttpHeaders headers = result.getResponseHeaders();
        assertThat(headers.getFirst(RATELIMIT_LIMIT_HEADER)).as("RateLimit-Limit header").isNotBlank();
        assertThat(headers.getFirst(RATELIMIT_REMAINING_HEADER)).as("RateLimit-Remaining header").isNotBlank();
        assertThat(headers.getFirst(RATELIMIT_RESET_HEADER)).as("RateLimit-Reset header").isNotBlank();
    }

    @Test
    @DisplayName("Exhausting the bucket yields 429 with Retry-After and an RFC 9457 problem body")
    default void shouldReject429WithProblemBodyOnceBucketExhausted() {

        // Act
        final HttpTestResult<byte[]> rejected = exhaustBucket();

        // Assert
        final HttpHeaders headers = rejected.getResponseHeaders();
        assertThat(rejected.getStatus().value()).as("status after exhausting the bucket")
            .isEqualTo(HttpStatus.TOO_MANY_REQUESTS.value());
        assertThat(headers.getFirst(HttpHeaders.RETRY_AFTER)).as("Retry-After header").isNotBlank();
        assertThat(rejectedBodyAndType(rejected, headers)).as("RFC 9457 problem body of correct content type")
            .contains("\"status\":429");
    }

    private static String rejectedBodyAndType(final HttpTestResult<byte[]> rejected, final HttpHeaders headers) {

        assertThat(headers.getContentType()).as("problem content type")
            .isNotNull()
            .satisfies(type -> assertThat(type.isCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)).isTrue());
        final byte[] body = rejected.getResponseBody();
        assertThat(body).as("problem body").isNotNull();
        return new String(body, StandardCharsets.UTF_8);
    }

    /**
     * Drives GETs against the rate-limited path until a {@code 429}
     * is observed, returning that rejected result. Fails the test
     * when no rejection appears within {@link #MAX_PROBE_REQUESTS}.
     *
     * @return The first {@code 429} exchange result.
     */
    private HttpTestResult<byte[]> exhaustBucket() {

        for (int attempt = 0; attempt < MAX_PROBE_REQUESTS; attempt++) {

            final HttpTestResult<byte[]> result = requestClient().get()
                .uri(getRateLimitedEndpointPath())
                .header(API_KEY_HEADER, SUITE_API_KEY)
                .header(TIER_HEADER, PROBE_TIER)
                .exchange()
                .expectBody()
                .returnResult();

            if (result.getStatus().value() == HttpStatus.TOO_MANY_REQUESTS.value()) {

                return result;
            }
        }
        throw new AssertionError(
            "Rate limit never triggered within " + MAX_PROBE_REQUESTS + " requests to " + getRateLimitedEndpointPath());
    }
}
