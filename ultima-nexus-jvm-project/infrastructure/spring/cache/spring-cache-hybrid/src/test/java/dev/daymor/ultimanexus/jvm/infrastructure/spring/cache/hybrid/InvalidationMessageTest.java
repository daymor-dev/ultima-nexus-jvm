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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link InvalidationMessage}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InvalidationMessageTest {

    /** Stable test origin UUID. */
    private static final UUID ORIGIN = UUID.fromString("11111111-2222-3333-4444-555555555555");

    /** Sample region for tests. */
    private static final String REGION = "company";

    /** Sample key for tests. */
    private static final String KEY = "acme";

    @Test
    void shouldEncodeKeySpecificMessageAsOriginPipeRegionPipeKey() {

        final InvalidationMessage message = new InvalidationMessage(ORIGIN, REGION, KEY);

        assertThat(message.encode()).isEqualTo(ORIGIN + "|" + REGION + "|" + KEY);
    }

    @Test
    void shouldEncodeRegionWideEvictionWithStarSentinel() {

        final InvalidationMessage message = new InvalidationMessage(ORIGIN, REGION, null);

        assertThat(message.encode()).isEqualTo(ORIGIN + "|" + REGION + "|*");
    }

    @Test
    void shouldDecodeKeySpecificWireFormat() {

        final InvalidationMessage decoded = InvalidationMessage.decode(ORIGIN + "|" + REGION + "|" + KEY);

        assertThat(decoded.origin()).isEqualTo(ORIGIN);
        assertThat(decoded.region()).isEqualTo(REGION);
        assertThat(decoded.key()).isEqualTo(KEY);
    }

    @Test
    void shouldDecodeRegionWideEvictionWireFormat() {

        final InvalidationMessage decoded = InvalidationMessage.decode(ORIGIN + "|" + REGION + "|*");

        assertThat(decoded.origin()).isEqualTo(ORIGIN);
        assertThat(decoded.region()).isEqualTo(REGION);
        assertThat(decoded.key()).isNull();
    }

    @Test
    void shouldRoundTripEncodeDecodeForKeySpecificMessage() {

        final InvalidationMessage original = new InvalidationMessage(ORIGIN, REGION, KEY);

        final InvalidationMessage decoded = InvalidationMessage.decode(original.encode());

        assertThat(decoded).isEqualTo(original);
    }

    @Test
    void shouldRoundTripEncodeDecodeForRegionWideEviction() {

        final InvalidationMessage original = new InvalidationMessage(ORIGIN, REGION, null);

        final InvalidationMessage decoded = InvalidationMessage.decode(original.encode());

        assertThat(decoded).isEqualTo(original);
    }

    @Test
    void shouldRejectMalformedWireFormatWithMissingSeparators() {

        assertThatIllegalArgumentException().isThrownBy(() -> InvalidationMessage.decode("not-a-valid-message"))
            .withMessageContaining("invalid invalidation message");
    }

    @Test
    void shouldRejectNullOrigin() {

        assertThatNullPointerException().isThrownBy(() -> new InvalidationMessage(null, REGION, KEY))
            .withMessage("origin");
    }

    @Test
    void shouldRejectNullRegion() {

        assertThatNullPointerException().isThrownBy(() -> new InvalidationMessage(ORIGIN, null, KEY))
            .withMessage("region");
    }
}
