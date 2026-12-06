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

package dev.daymor.ultimanexus.jvm.application.contract.persistence;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PersistencePolicy}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PersistencePolicyTest {

    /** A retry policy that actually retries. */
    private static final RetryPolicy RETRYING
        = new RetryPolicy(3, Duration.ofMillis(100), 2.0, Duration.ofSeconds(1), true);

    @Test
    void shouldReportBehaviorWhenRetryEnabled() {

        final PersistencePolicy policy = new PersistencePolicy("aggressive", RETRYING, false, false);

        assertThat(policy.hasAnyBehavior()).isTrue();
    }

    @Test
    void shouldReportBehaviorWhenReplicaEnabled() {

        final PersistencePolicy policy = new PersistencePolicy("read", RetryPolicy.disabled(), true, false);

        assertThat(policy.hasAnyBehavior()).isTrue();
    }

    @Test
    void shouldReportBehaviorWhenPortMetricsEnabled() {

        final PersistencePolicy policy = new PersistencePolicy("metered", RetryPolicy.disabled(), false, true);

        assertThat(policy.hasAnyBehavior()).isTrue();
    }

    @Test
    void shouldReportNoBehaviorForInertPolicy() {

        assertThat(PersistencePolicy.inert().hasAnyBehavior()).isFalse();
    }

    @Test
    void shouldNameInertPolicyDefault() {

        assertThat(PersistencePolicy.inert().name()).isEqualTo(PersistencePolicy.DEFAULT_NAME);
    }

    @Test
    void shouldRejectBlankName() {

        assertThatThrownBy(() -> new PersistencePolicy(" ", RetryPolicy.disabled(), false, false))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("name");
    }
}
