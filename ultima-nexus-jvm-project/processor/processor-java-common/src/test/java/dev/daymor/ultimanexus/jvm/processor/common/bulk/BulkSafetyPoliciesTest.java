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

package dev.daymor.ultimanexus.jvm.processor.common.bulk;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BulkSafetyPolicies}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkSafetyPoliciesTest {

    @Test
    void shouldReturnInheritOnBothKnobsForInheritAll() {

        // Act
        final BulkSafetyPolicies policies = BulkSafetyPolicies.inheritAll();

        // Assert
        assertThat(policies.filterRequired()).isEqualTo(BulkSafety.INHERIT);
        assertThat(policies.idempotencyRequired()).isEqualTo(BulkSafety.INHERIT);
    }

    @Test
    void shouldShareInheritAllInstanceAcrossCalls() {

        // Act / Assert
        assertThat(BulkSafetyPolicies.inheritAll()).isSameAs(BulkSafetyPolicies.inheritAll());
    }

    @Test
    void shouldRejectNullFilterRequired() {

        // Act / Assert
        assertThatThrownBy(() -> new BulkSafetyPolicies(null, BulkSafety.INHERIT))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("filterRequired");
    }

    @Test
    void shouldRejectNullIdempotencyRequired() {

        // Act / Assert
        assertThatThrownBy(() -> new BulkSafetyPolicies(BulkSafety.INHERIT, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("idempotencyRequired");
    }

    @Test
    void shouldExposeExplicitlySuppliedPolicyValues() {

        // Act
        final BulkSafetyPolicies policies = new BulkSafetyPolicies(BulkSafety.ENFORCE, BulkSafety.WARN);

        // Assert
        assertThat(policies.filterRequired()).isEqualTo(BulkSafety.ENFORCE);
        assertThat(policies.idempotencyRequired()).isEqualTo(BulkSafety.WARN);
    }
}
