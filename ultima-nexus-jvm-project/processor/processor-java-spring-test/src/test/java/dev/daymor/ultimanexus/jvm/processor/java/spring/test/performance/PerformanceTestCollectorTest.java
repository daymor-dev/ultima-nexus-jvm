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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.performance;

import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link PerformanceTestCollector}'s stack gate.
 *
 * <p>
 * A benchmark drives the application over real HTTP, so both the blocking
 * and the reactive REST surfaces are measurable. These pin that: the gate
 * previously accepted only the blocking surface, so a reactive entity
 * asking for {@code performance = true} silently generated nothing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PerformanceTestCollectorTest {

    @Test
    void shouldBenchmarkWhenEntityExposesBlockingRest() {

        final AdapterPlan plan = planOf(InputAdapterKind.REST, OutputAdapterKind.JPA);

        assertThat(PerformanceTestCollector.hasBenchmarkableInput(plan)).isTrue();
    }

    @Test
    void shouldBenchmarkWhenEntityExposesReactiveRest() {

        final AdapterPlan plan = planOf(InputAdapterKind.REACTIVE_REST, OutputAdapterKind.R2DBC);

        assertThat(PerformanceTestCollector.hasBenchmarkableInput(plan))
            .as("a reactive REST surface is driven over the same HTTP wire as a blocking one")
            .isTrue();
    }

    @Test
    void shouldNotBenchmarkWhenEntityExposesNoRestSurface() {

        final AdapterPlan plan = planOf(InputAdapterKind.MESSAGING, OutputAdapterKind.JPA);

        assertThat(PerformanceTestCollector.hasBenchmarkableInput(plan))
            .as("a benchmark needs an HTTP surface to drive")
            .isFalse();
    }

    private static AdapterPlan planOf(final InputAdapterKind input, final OutputAdapterKind output) {

        return new AdapterPlan(EnumSet.of(input), EnumSet.of(output));
    }
}
