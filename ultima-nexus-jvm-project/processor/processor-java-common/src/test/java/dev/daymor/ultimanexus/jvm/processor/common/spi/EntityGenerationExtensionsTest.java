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

package dev.daymor.ultimanexus.jvm.processor.common.spi;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link EntityGenerationExtensions} — verify
 * ordering, empty registry behaviour, and fan-out semantics.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityGenerationExtensionsTest {

    /** Priority used for the "lower-order" ordered-extension test. */
    private static final int ORDER_LOW = 50;

    /** Priority used for the "mid-order" ordered-extension test. */
    private static final int ORDER_MID = 100;

    /** Priority used for the "higher-order" ordered-extension test. */
    private static final int ORDER_HIGH = 200;

    /** Priority used for the first extension in ordering tests. */
    private static final int ORDER_FIRST = 10;

    /** Priority used for the second extension in ordering tests. */
    private static final int ORDER_SECOND = 20;

    /** A priority no registered extension will ever match. */
    private static final int ORDER_MISMATCH = 999;

    @Test
    void shouldReturnEmptyRegistryWhenNoExtensionsProvided() {

        // Arrange / Act
        final EntityGenerationExtensions registry = EntityGenerationExtensions.empty();

        // Assert
        assertThat(registry.isEmpty()).isTrue();
        assertThat(registry.size()).isZero();
        assertThat(registry.asList()).isEmpty();
    }

    @Test
    void shouldSortExtensionsByOrderAscending() {

        // Arrange
        final EntityGenerationExtension lower = new OrderedExtension(ORDER_LOW);
        final EntityGenerationExtension higher = new OrderedExtension(ORDER_HIGH);
        final EntityGenerationExtension mid = new OrderedExtension(ORDER_MID);

        // Act
        final EntityGenerationExtensions registry = EntityGenerationExtensions.of(List.of(higher, lower, mid));

        // Assert — ordered 50, 100, 200
        assertThat(registry.asList()).containsExactly(lower, mid, higher);
    }

    @Test
    void shouldBreakOrderTiesAlphabeticallyByClassName() {

        // Arrange
        final EntityGenerationExtension alpha = new AlphaExtension();
        final EntityGenerationExtension beta = new BetaExtension();

        // Act — both have the same order; alphabetical tiebreak wins
        final EntityGenerationExtensions registry = EntityGenerationExtensions.of(List.of(beta, alpha));

        // Assert
        assertThat(registry.asList()).containsExactly(alpha, beta);
    }

    @Test
    void shouldInvokeForEachOnEveryRegisteredExtensionInOrder() {

        // Arrange
        final EntityGenerationExtension first = new OrderedExtension(ORDER_FIRST);
        final EntityGenerationExtension second = new OrderedExtension(ORDER_SECOND);
        final EntityGenerationExtensions registry = EntityGenerationExtensions.of(List.of(second, first));
        final List<EntityGenerationExtension> visited = new ArrayList<>();

        // Act
        registry.forEach(visited::add);

        // Assert
        assertThat(visited).containsExactly(first, second);
    }

    @Test
    void shouldReturnAnyMatchTrueWhenAtLeastOneExtensionMatches() {

        // Arrange
        final EntityGenerationExtensions registry = EntityGenerationExtensions
            .of(List.of(new OrderedExtension(ORDER_FIRST), new OrderedExtension(ORDER_SECOND)));

        // Act / Assert
        assertThat(registry.anyMatch(ext -> ext.order() == ORDER_SECOND)).isTrue();
        assertThat(registry.anyMatch(ext -> ext.order() == ORDER_MISMATCH)).isFalse();
    }

    @Test
    @SuppressWarnings("PMD.UseProperClassLoader")
    void shouldDiscoverExtensionsViaServiceLoader() {

        // Arrange — the test classpath ships a META-INF/services
        // file pointing at LoaderProbeExtension.
        // getClass().getClassLoader() is the correct choice for a
        // plain unit test; the PMD J2EE advice does not apply.
        // Act
        final EntityGenerationExtensions registry = EntityGenerationExtensions.load(getClass().getClassLoader());

        // Assert — the test extension is discovered, with its
        // published order preserved
        assertThat(registry.asList()).anySatisfy(ext -> assertThat(ext).isInstanceOf(LoaderProbeExtension.class)
            .matches(candidate -> candidate.order() == LoaderProbeExtension.MARKER_ORDER));
    }

    private static final class OrderedExtension implements EntityGenerationExtension {

        /** The priority exposed via {@link #order()}. */
        private final int priority;

        private OrderedExtension(final int priority) {

            this.priority = priority;
        }

        @Override
        public int order() {

            return priority;
        }
    }

    private static final class AlphaExtension implements EntityGenerationExtension {}

    private static final class BetaExtension implements EntityGenerationExtension {}
}
