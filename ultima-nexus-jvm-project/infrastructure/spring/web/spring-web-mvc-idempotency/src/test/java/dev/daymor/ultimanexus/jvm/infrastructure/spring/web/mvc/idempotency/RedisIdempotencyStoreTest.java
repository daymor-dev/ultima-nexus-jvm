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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link RedisIdempotencyStore}, exercising the
 * prefixed-key reads and TTL-bearing writes against a mocked
 * {@link RedisTemplate}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class RedisIdempotencyStoreTest {

    /** The claim timeout of the stores under test. */
    private static final Duration CLAIM_TIMEOUT = Duration.ofSeconds(30);

    /** The key the caller supplies, before the namespace prefix is applied. */
    private static final String KEY = "a1b2c3";

    /** The namespaced key the store reads and writes under. */
    private static final String PREFIXED_KEY = "ultima-nexus:idempotency:" + KEY;

    /** The namespaced key a claim is kept under. */
    private static final String CLAIM_KEY = "ultima-nexus:idempotency:claim:" + KEY;

    /** The TTL the store applies to every write. */
    private static final Duration TTL = Duration.ofMinutes(10);

    /** HTTP 201 Created status of the sample response. */
    private static final int CREATED = 201;

    /** Mock Redis template. */
    @Mock
    private RedisTemplate<String, CachedIdempotentResponse> redisTemplate;

    /** Mock value operations returned by the template. */
    @Mock
    private ValueOperations<String, CachedIdempotentResponse> valueOperations;

    @Test
    void shouldClaimWithSetIfAbsentAndTheClaimTimeout() {

        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.setIfAbsent(eq(CLAIM_KEY), any(), eq(CLAIM_TIMEOUT))).willReturn(true, false);
        final RedisIdempotencyStore store = new RedisIdempotencyStore(redisTemplate, TTL, CLAIM_TIMEOUT);

        assertThat(store.claim(KEY)).isEqualTo(InFlightKeys.Outcome.ACQUIRED);
        assertThat(store.claim(KEY)).isEqualTo(InFlightKeys.Outcome.DUPLICATE);
    }

    @Test
    void shouldReleaseTheClaimByDeletingItsKey() {

        final RedisIdempotencyStore store = new RedisIdempotencyStore(redisTemplate, TTL, CLAIM_TIMEOUT);

        store.release(KEY);

        then(redisTemplate).should().delete(CLAIM_KEY);
    }

    @Test
    void shouldStoreUnderPrefixedKeyWithTtlWhenStoring() {

        // Arrange
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        final RedisIdempotencyStore store = new RedisIdempotencyStore(redisTemplate, TTL, CLAIM_TIMEOUT);
        final CachedIdempotentResponse response = response();

        // Act
        store.store(KEY, response);

        // Assert
        then(valueOperations).should().set(PREFIXED_KEY, response, TTL);
    }

    @Test
    void shouldReturnEntryUnderPrefixedKeyWhenPresent() {

        // Arrange
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        final CachedIdempotentResponse response = response();
        given(valueOperations.get(PREFIXED_KEY)).willReturn(response);
        final RedisIdempotencyStore store = new RedisIdempotencyStore(redisTemplate, TTL, CLAIM_TIMEOUT);

        // Act
        final Optional<CachedIdempotentResponse> result = store.lookup(KEY);

        // Assert
        assertThat(result).contains(response);
    }

    @Test
    void shouldReturnEmptyWhenKeyAbsent() {

        // Arrange
        given(redisTemplate.opsForValue()).willReturn(valueOperations);
        given(valueOperations.get(PREFIXED_KEY)).willReturn(null);
        final RedisIdempotencyStore store = new RedisIdempotencyStore(redisTemplate, TTL, CLAIM_TIMEOUT);

        // Act
        final Optional<CachedIdempotentResponse> result = store.lookup(KEY);

        // Assert
        assertThat(result).isEmpty();
    }

    @Test
    void shouldRejectNonPositiveTtl() {

        assertThatThrownBy(() -> new RedisIdempotencyStore(redisTemplate, Duration.ZERO, CLAIM_TIMEOUT))
            .isInstanceOf(IllegalArgumentException.class);
    }

    private static CachedIdempotentResponse response() {

        return new CachedIdempotentResponse(CREATED, "{\"id\":1}".getBytes(StandardCharsets.UTF_8), "application/json",
            "deadbeef");
    }
}
