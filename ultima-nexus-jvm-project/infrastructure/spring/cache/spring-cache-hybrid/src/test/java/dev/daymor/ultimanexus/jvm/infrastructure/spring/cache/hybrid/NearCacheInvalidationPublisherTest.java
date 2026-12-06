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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.hybrid;

import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link NearCacheInvalidationPublisher}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class NearCacheInvalidationPublisherTest {

    /** Stable test origin UUID. */
    private static final UUID ORIGIN = UUID.fromString("11111111-2222-3333-4444-555555555555");

    /** Sample pub/sub channel name. */
    private static final String CHANNEL = "ultima-nexus.cache.invalidate";

    /** Sample region used in published messages. */
    private static final String REGION = "company";

    /** Sample key used in published messages. */
    private static final String KEY = "acme";

    /** Mocked Redis template verifying publish calls. */
    @Mock
    private StringRedisTemplate redisTemplate;

    @Test
    void shouldPublishEncodedMessageForKeySpecificInvalidation() {

        final NearCacheInvalidationPublisher publisher
            = new NearCacheInvalidationPublisher(redisTemplate, CHANNEL, ORIGIN);

        publisher.publish(REGION, KEY);

        then(redisTemplate).should().convertAndSend(CHANNEL, ORIGIN + "|" + REGION + "|" + KEY);
    }

    @Test
    void shouldPublishStarSentinelForRegionWideEviction() {

        final NearCacheInvalidationPublisher publisher
            = new NearCacheInvalidationPublisher(redisTemplate, CHANNEL, ORIGIN);

        publisher.publish(REGION, null);

        then(redisTemplate).should().convertAndSend(CHANNEL, ORIGIN + "|" + REGION + "|*");
    }

    @Test
    void shouldExposeConfiguredOrigin() {

        final NearCacheInvalidationPublisher publisher
            = new NearCacheInvalidationPublisher(redisTemplate, CHANNEL, ORIGIN);

        assertThat(publisher.origin()).isEqualTo(ORIGIN);
    }
}
