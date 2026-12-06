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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link WebhookProperties}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookPropertiesTest {

    /** How many attempts a delivery gets. */
    private static final int MAX_ATTEMPTS = 6;

    /** The wait before the second attempt. */
    private static final Duration INITIAL_DELAY = Duration.ofSeconds(30);

    /** How much each successive wait grows by. */
    private static final double MULTIPLIER = 3.0;

    /** The longest wait between two attempts. */
    private static final Duration MAX_DELAY = Duration.ofHours(2);

    /** How long one delivery attempt may take. */
    private static final Duration REQUEST_TIMEOUT = Duration.ofSeconds(10);

    /** How many deliveries one drain pass attempts. */
    private static final int BATCH_SIZE = 100;

    @Test
    void shouldRejectTheLeaseWhenItDoesNotOutlastTheRequestTimeout() {

        // A claim that lapses mid-attempt would let a second instance send the same delivery.
        assertThatThrownBy(() -> properties(REQUEST_TIMEOUT)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("claim-lease");
    }

    @Test
    void shouldKeepTheLeaseWhenItOutlastsTheRequestTimeout() {

        final Duration lease = Duration.ofMinutes(2);

        assertThat(properties(lease).claimLease()).isEqualTo(lease);
    }

    private static WebhookProperties properties(final Duration claimLease) {

        return new WebhookProperties(MAX_ATTEMPTS, INITIAL_DELAY, MULTIPLIER, MAX_DELAY, REQUEST_TIMEOUT, BATCH_SIZE,
            claimLease);
    }
}
