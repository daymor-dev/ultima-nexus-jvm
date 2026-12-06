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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.EnumSet;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ControllerSurfaceFlags#servedBy(AdapterPlan)}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ControllerSurfaceFlagsTest {

    /** The cache backend the fixtures name. */
    private static final String CACHE_BACKEND = "caffeine";

    @Test
    void shouldKeepAggregateWhenServedByReactiveStack() {

        final ControllerSurfaceFlags served = readSurface().servedBy(reactivePlan());

        assertThat(served.queries().hasAggregate()).isTrue();
    }

    @Test
    void shouldDropFullTextSearchWhenServedByReactiveStack() {

        final ControllerSurfaceFlags served = readSurface().servedBy(reactivePlan());

        assertThat(served.queries().hasFullTextSearch()).isFalse();
    }

    @Test
    void shouldKeepEverySurfaceWhenServedByServletStack() {

        final ControllerSurfaceFlags flags = readSurface();
        final AdapterPlan servlet
            = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA));

        assertThat(flags.servedBy(servlet)).isEqualTo(flags);
    }

    @Test
    void shouldNarrowEveryUnsupportedSurfaceWhenServedByReactiveStack() {

        final ControllerSurfaceFlags served = everySurface().servedBy(reactivePlan());

        assertThat(served)
            .isEqualTo(new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, true, true, true),
                new ControllerSurfaceFlags.Queries(true, true, true, false, false),
                new ControllerSurfaceFlags.Writes(true, true, true, true, true), ControllerSurfaceFlags.Bulk.NONE,
                new ControllerSurfaceFlags.Contract(true, true, true, true, false),
                new ControllerSurfaceFlags.Behaviour(true, false, false, true, true),
                new ControllerSurfaceFlags.Classpath(true, true, true, null)));
    }

    @Test
    void shouldKeepTheRateLimitWhenServedByReactiveStack() {

        final ControllerSurfaceFlags served = everySurface().servedBy(reactivePlan());

        assertThat(served.behaviour().isRateLimited()).as("the reactive web filter enforces the entity's limit")
            .isTrue();
    }

    @Test
    void shouldKeepTheCachePolicyButNotTheCacheStatisticsEndpointWhenServedByReactiveStack() {

        final ControllerSurfaceFlags served = everySurface().servedBy(reactivePlan());

        assertThat(served.behaviour().isCached()).as("the Cache-Control header is the reactive half of @Cached")
            .isTrue();
        assertThat(served.hasCacheStatistics()).as("the reactive stack serves no /actuator/cachestats").isFalse();
    }

    private static AdapterPlan reactivePlan() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_REST), EnumSet.of(OutputAdapterKind.R2DBC));
    }

    private static ControllerSurfaceFlags everySurface() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, true, true, true),
            new ControllerSurfaceFlags.Queries(true, true, true, true, true),
            new ControllerSurfaceFlags.Writes(true, true, true, true, true),
            new ControllerSurfaceFlags.Bulk(true, true, true, true, true, true, true),
            new ControllerSurfaceFlags.Contract(true, true, true, true, true),
            new ControllerSurfaceFlags.Behaviour(true, true, true, true, true),
            new ControllerSurfaceFlags.Classpath(true, true, true, CACHE_BACKEND));
    }

    private static ControllerSurfaceFlags readSurface() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, true, false),
            new ControllerSurfaceFlags.Queries(true, true, true, true, true),
            new ControllerSurfaceFlags.Writes(true, false, false, false, false), ControllerSurfaceFlags.Bulk.NONE,
            ControllerSurfaceFlags.Contract.NONE, ControllerSurfaceFlags.Behaviour.NONE,
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
