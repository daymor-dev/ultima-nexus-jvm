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

package dev.daymor.ultimanexus.jvm.test.functional.spring.idempotency;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface for the {@code Idempotency-Key}
 * replay-on-retry workflow per
 * {@code draft-ietf-httpapi-idempotency-key-header}.
 *
 * <p>
 * Provides default tests covering:
 * </p>
 * <ul>
 * <li>POSTing the same body twice with the same
 * {@code Idempotency-Key} returns the cached response on
 * the second call (byte-for-byte body equality).</li>
 * <li>The replay response carries
 * {@code Cache-Control: no-store} so intermediaries do not
 * cache the replay.</li>
 * <li>Reusing the same key with a different body returns
 * {@code 422 Unprocessable Content} per the IETF draft.</li>
 * </ul>
 *
 * <p>
 * The TTL-expiry assertion is not part of the default suite
 * because the framework's default 10-minute TTL would make the
 * test slow; applications that want to assert TTL behaviour can
 * lower the configured TTL in a test profile and write their own
 * focused test.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class TagIdempotencyFT implements FTIdempotencyKeyTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/tags";
 *     }
 *
 *     @Override
 *     public String createWriteRequestJson() {
 *
 *         return "{\"label\":\"" + UUID.randomUUID() + "\"}";
 *     }
 *
 *     @Override
 *     public String getIdempotencyKeyForRequest() {
 *
 *         return "test-key-" + System.nanoTime();
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTIdempotencyTestBase
 * @since  0.9.0
 */
public interface FTIdempotencyKeyTest extends FTIdempotencyTestBase {

    /** Request header carrying the client-supplied idempotency key. */
    String IDEMPOTENCY_KEY_HEADER = "Idempotency-Key";

    /** Expected {@code Cache-Control} value on replay responses. */
    String NO_STORE = "no-store";

    /** HTTP status returned when a key is reused with a different body. */
    int UNPROCESSABLE_CONTENT = 422;

    @Test
    @DisplayName("POST with same Idempotency-Key and same body replays the cached response")
    default void shouldReplayCachedResponseWhenSameKeyAndSameBody() {

        // Arrange
        final String key = getIdempotencyKeyForRequest();
        final String body = createWriteRequestJson();

        // Act
        final byte[] firstBody = requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY_HEADER, key)
            .body(body)
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectBody()
            .returnResult()
            .getResponseBody();
        final byte[] replayBody = requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY_HEADER, key)
            .body(body)
            .exchange()
            .expectStatus()
            .is2xxSuccessful()
            .expectHeader()
            .valueEquals(HttpHeaders.CACHE_CONTROL, NO_STORE)
            .expectBody()
            .returnResult()
            .getResponseBody();

        // Assert
        assertThat(replayBody).as("Replay with same key must return byte-equal body").isEqualTo(firstBody);
    }

    @Test
    @DisplayName("POST with same Idempotency-Key and different body returns 422")
    default void shouldReturn422WhenSameKeyReusedWithDifferentBody() {

        // Arrange
        final String key = getIdempotencyKeyForRequest();
        final String originalBody = createWriteRequestJson();
        final String differentBody = createWriteRequestJson();
        assertThat(differentBody).as("Test prerequisite: createWriteRequestJson() must yield distinct payloads")
            .isNotEqualTo(originalBody);

        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY_HEADER, key)
            .body(originalBody)
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        // Act / Assert
        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .header(IDEMPOTENCY_KEY_HEADER, key)
            .body(differentBody)
            .exchange()
            .expectStatus()
            .isEqualTo(UNPROCESSABLE_CONTENT);
    }
}
