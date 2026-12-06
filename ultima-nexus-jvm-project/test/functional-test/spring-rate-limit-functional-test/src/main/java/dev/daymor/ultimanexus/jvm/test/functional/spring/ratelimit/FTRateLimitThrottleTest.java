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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface verifying the wire contract of a throttling rate limit —
 * {@code @RateLimit(onExceed = "THROTTLE")} — on an endpoint whose entity carries it.
 *
 * <p>
 * A throttled caller that empties its bucket is held until a token refills and then served, instead of being refused.
 * The suite drives more requests than the bucket holds, under the small {@code probe} tier the showcase entity
 * declares, and asserts that every one is served and that the bucket really ran dry along the way — so the requests
 * past it were waited for, not simply within the limit.
 * </p>
 *
 * <p>
 * The probe tier must refill well within the throttle's maximum wait
 * ({@code ultima-nexus.rate-limit.throttle.max-wait}, five seconds by default), or the held requests are refused
 * with {@code 429} as the cap requires; a few tokens a second is the intended shape.
 * </p>
 *
 * {@snippet :
 *
 * class ThrottledNoteFT implements FTRateLimitThrottleTest {
 *
 *     @Override
 *     public String getRateLimitedEndpointPath() {
 *
 *         return "/api/throttled-notes";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTRateLimitTest
 * @since  0.9.0
 */
public interface FTRateLimitThrottleTest extends FTTestBase {

    /**
     * Requests the suite sends: more than the probe tier's bucket holds, so the last ones find it empty and have to
     * wait for their refill.
     */
    int THROTTLE_PROBE_REQUESTS = 10;

    /** The remaining-token count a request reports when it spent the bucket's last token. */
    String EMPTY_BUCKET = "0";

    /**
     * Returns the path of an endpoint whose entity carries a throttling {@code @RateLimit}.
     *
     * @return The path of a throttled endpoint.
     */
    String getRateLimitedEndpointPath();

    @Test
    @DisplayName("Requests past an exhausted bucket are held until a token refills, never refused")
    default void shouldServeEveryRequestPastExhaustedBucket() {

        // Arrange
        boolean bucketRanDry = false;

        for (int attempt = 0; attempt < THROTTLE_PROBE_REQUESTS; attempt++) {

            // Act
            final HttpTestResult<byte[]> result = requestClient().get()
                .uri(getRateLimitedEndpointPath())
                .header(FTRateLimitTest.API_KEY_HEADER, FTRateLimitTest.SUITE_API_KEY)
                .header(FTRateLimitTest.TIER_HEADER, FTRateLimitTest.PROBE_TIER)
                .exchange()
                .expectBody()
                .returnResult();

            // Assert
            assertThat(result.getStatus().value()).as("status of throttled request %d", attempt + 1)
                .isEqualTo(HttpStatus.OK.value());
            bucketRanDry |= EMPTY_BUCKET
                .equals(result.getResponseHeaders().getFirst(FTRateLimitTest.RATELIMIT_REMAINING_HEADER));
        }
        assertThat(bucketRanDry).as("the probe tier's bucket never ran dry, so no request was throttled").isTrue();
    }
}
