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

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.cache.Cache;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.data.redis.connection.Message;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link NearCacheInvalidationListener}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class NearCacheInvalidationListenerTest {

    /** This JVM's stable instance identifier. */
    private static final UUID LOCAL_ORIGIN = UUID.fromString("11111111-2222-3333-4444-555555555555");

    /** A foreign JVM's instance identifier. */
    private static final UUID REMOTE_ORIGIN = UUID.fromString("99999999-8888-7777-6666-555555555555");

    /** Sample region used in the published messages. */
    private static final String REGION = "company";

    /** Sample key used in the published messages. */
    private static final String KEY = "acme";

    /** Sample value used to verify the near-cache state after a message. */
    private static final String STILL_HERE = "still-here";

    /** Mocked Redis pub/sub message wrapping a wire-format payload. */
    @Mock
    private Message message;

    /** Local Caffeine cache manager whose near-cache the listener evicts on incoming messages. */
    private CaffeineCacheManager nearManager;

    /** Listener under test. */
    private NearCacheInvalidationListener listener;

    @BeforeEach
    void setUp() {

        nearManager = new CaffeineCacheManager(REGION);
        listener = new NearCacheInvalidationListener(nearManager, LOCAL_ORIGIN);
    }

    @Test
    void shouldEvictNearKeyOnRemoteKeySpecificMessage() {

        final Cache near = nearManager.getCache(REGION);
        assertThat(near).isNotNull();
        near.put(KEY, "stale");
        givenWire(new InvalidationMessage(REMOTE_ORIGIN, REGION, KEY).encode());

        listener.onMessage(message, null);

        assertThat(near.get(KEY)).isNull();
    }

    @Test
    void shouldClearNearRegionOnRemoteRegionWideMessage() {

        final Cache near = nearManager.getCache(REGION);
        assertThat(near).isNotNull();
        near.put("k1", "v1");
        near.put("k2", "v2");
        givenWire(new InvalidationMessage(REMOTE_ORIGIN, REGION, null).encode());

        listener.onMessage(message, null);

        assertThat(near.get("k1")).isNull();
        assertThat(near.get("k2")).isNull();
    }

    @Test
    void shouldIgnoreSelfPublishedMessage() {

        final Cache near = nearManager.getCache(REGION);
        assertThat(near).isNotNull();
        near.put(KEY, STILL_HERE);
        givenWire(new InvalidationMessage(LOCAL_ORIGIN, REGION, KEY).encode());

        listener.onMessage(message, null);

        final Cache.ValueWrapper wrapper = near.get(KEY);
        assertThat(wrapper).isNotNull();
        assertThat(wrapper.get()).isEqualTo(STILL_HERE);
    }

    @Test
    void shouldSwallowMalformedWirePayload() {

        givenWire("not-a-valid-message");

        listener.onMessage(message, null);

        assertThat(nearManager.getCache(REGION)).isNotNull();
    }

    @Test
    void shouldSwallowUnknownRegion() {

        givenWire(new InvalidationMessage(REMOTE_ORIGIN, "unknown-region", KEY).encode());

        listener.onMessage(message, null);

        assertThat(nearManager.getCache(REGION)).isNotNull();
    }

    private void givenWire(final String payload) {

        org.mockito.BDDMockito.given(message.getBody()).willReturn(payload.getBytes(StandardCharsets.UTF_8));
    }
}
