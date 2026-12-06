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

package dev.daymor.ultimanexus.jvm.application.contract.saga;

import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SagaContext}.
 *
 * <p>
 * Immutability is the property under test: a compensation must see
 * exactly what its own action published, which only holds if publishing
 * never mutates a context another step already holds.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SagaContextTest {

    /** The key the tests publish under. */
    private static final String KEY = "reservationId";

    /** The value the tests publish. */
    private static final String VALUE = "R-1";

    /** The first key of the ordering test. */
    private static final String FIRST = "first";

    /** The second key of the ordering test. */
    private static final String SECOND = "second";

    /** The third key of the ordering test. */
    private static final String THIRD = "third";

    /** A second key used to prove publishing does not mutate. */
    private static final String OTHER = "other";

    @Test
    void shouldReadBackThePublishedValue() {

        final SagaContext context = SagaContext.of(KEY, VALUE);

        assertThat(context.get(KEY, String.class)).contains(VALUE);
    }

    @Test
    void shouldLeaveTheOriginalUnchangedWhenPublishing() {

        final SagaContext original = SagaContext.of(KEY, VALUE);
        final SagaContext derived = original.with(OTHER, "X");

        assertThat(original.asMap()).containsOnlyKeys(KEY);
        assertThat(derived.asMap()).containsOnlyKeys(KEY, OTHER);
    }

    @Test
    void shouldReportNothingForTheUnpublishedKey() {

        assertThat(SagaContext.empty().get(KEY, String.class)).isEmpty();
    }

    @Test
    void shouldNameTheMissingKeyWhenTheRequiredValueIsAbsent() {

        assertThatThrownBy(() -> SagaContext.empty().require(KEY, String.class))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining(KEY);
    }

    @Test
    void shouldReplaceTheValueWhenPublishingUnderTheExistingKey() {

        final SagaContext context = SagaContext.of(KEY, VALUE).with(KEY, "R-2");

        assertThat(context.require(KEY, String.class)).isEqualTo("R-2");
    }

    @Test
    void shouldPreservePublicationOrder() {

        final SagaContext context = SagaContext.of(FIRST, 1).with(SECOND, 2).with(THIRD, 3);

        assertThat(context.asMap().keySet()).containsExactly(FIRST, SECOND, THIRD);
    }

    @Test
    void shouldCarryEveryValueWhenBuiltFromMap() {

        final SagaContext context = SagaContext.ofAll(Map.of(KEY, VALUE));

        assertThat(context.require(KEY, String.class)).isEqualTo(VALUE);
    }
}
