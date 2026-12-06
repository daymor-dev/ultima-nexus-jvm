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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import com.squareup.javapoet.CodeBlock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheControlSpec;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the cache, HATEOAS and aggregate suites an entity is given follow the facts the generator holds,
 * so none of them can only skip at run time.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class StaticSuiteGatesTest {

    /** The group-by field of the probe aggregate. */
    private static final String GROUP_FIELD = "status";

    /** A cache-control plan emitting a positive {@code max-age}. */
    private static final CacheControlSpec POSITIVE
        = new CacheControlSpec(true, 600L, CacheControlSpec.SCOPE_PUBLIC, false);

    /** A cache-control plan emitting {@code no-store}. */
    private static final CacheControlSpec NO_STORE
        = new CacheControlSpec(true, 600L, CacheControlSpec.SCOPE_PUBLIC, true);

    /** An aggregate plan with a filterable scalar to compose with. */
    private static final AggregatePlan FILTERABLE
        = new AggregatePlan(GROUP_FIELD, CodeBlock.of("$S", "A"), CodeBlock.of("$S", "B"), "A", "B", "name");

    /** An aggregate plan without one. */
    private static final AggregatePlan UNFILTERABLE
        = new AggregatePlan(GROUP_FIELD, CodeBlock.of("$S", "A"), CodeBlock.of("$S", "B"), "A", "B", null);

    @Test
    @DisplayName("Should assert the positive Cache-Control header of a cached entity")
    void shouldAssertThePositiveHeaderOfCachedEntity() {

        assertThat(CacheAccessMethods.controlSuite(flags(true, true, false), POSITIVE))
            .contains(SpringTestClassNames.FT_CACHE_CONTROL_TEST);
    }

    @Test
    @DisplayName("Should assert no-store for a cached entity whose HTTP policy suppresses caching")
    void shouldAssertNoStoreWhenTheHttpPolicySuppressesCaching() {

        assertThat(CacheAccessMethods.controlSuite(flags(true, true, false), NO_STORE))
            .contains(FtFactSuiteNames.CACHE_NO_STORE);
    }

    @Test
    @DisplayName("Should assert no max-age on the entity's own collection when it opts into no HTTP caching")
    void shouldAssertTheAbsenceOfMaxAgeForAnUncachedEntity() {

        assertThat(CacheAccessMethods.controlSuite(flags(false, true, false), CacheControlSpec.disabled()))
            .contains(FtFactSuiteNames.UNCACHED_RESOURCE);
        assertThat(CacheAccessMethods.controlSuite(flags(true, true, false), CacheControlSpec.disabled()))
            .contains(FtFactSuiteNames.UNCACHED_RESOURCE);
    }

    @Test
    @DisplayName("Should select no cache suite for an entity without a collection endpoint")
    void shouldSelectNoCacheSuiteWithoutCollectionEndpoint() {

        assertThat(CacheAccessMethods.controlSuite(flags(true, false, false), POSITIVE)).isEmpty();
        assertThat(CacheAccessMethods.controlSuite(flags(false, false, false), CacheControlSpec.disabled())).isEmpty();
    }

    @Test
    @DisplayName("Should select the embedded-collection suite only for an entity with a collection endpoint")
    void shouldSelectEmbeddedSuiteOnlyWithCollectionEndpoint() {

        assertThat(HateoasAccessMethods.embeddedApplies(flags(false, true, true))).isTrue();
        assertThat(HateoasAccessMethods.embeddedApplies(flags(false, false, true))).isFalse();
        assertThat(HateoasAccessMethods.embeddedApplies(flags(false, true, false))).isFalse();
    }

    @Test
    @DisplayName("Should select the filter-composition suite only for an aggregate with a filterable scalar")
    void shouldSelectCompositionSuiteOnlyWithFilterableScalar() {

        final ControllerSurfaceFlags aggregate = aggregateFlags();

        assertThat(AggregateAccessMethods.filterCompositionApplies(aggregate, FILTERABLE)).isTrue();
        assertThat(AggregateAccessMethods.filterCompositionApplies(aggregate, UNFILTERABLE)).isFalse();
        assertThat(AggregateAccessMethods.filterCompositionApplies(aggregate, null)).isFalse();
        assertThat(AggregateAccessMethods.filterCompositionApplies(flags(false, true, false), FILTERABLE)).isFalse();
    }

    private static ControllerSurfaceFlags aggregateFlags() {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, true, false),
            new ControllerSurfaceFlags.Queries(true, false, true, false, true), ControllerSurfaceFlags.Writes.NONE,
            ControllerSurfaceFlags.Bulk.NONE, ControllerSurfaceFlags.Contract.NONE,
            ControllerSurfaceFlags.Behaviour.NONE, ControllerSurfaceFlags.Classpath.NONE);
    }

    private static ControllerSurfaceFlags flags(final boolean cached, final boolean findAll, final boolean hateoas) {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(true, false, findAll, false),
            ControllerSurfaceFlags.Queries.NONE, ControllerSurfaceFlags.Writes.NONE, ControllerSurfaceFlags.Bulk.NONE,
            ControllerSurfaceFlags.Contract.NONE,
            new ControllerSurfaceFlags.Behaviour(cached, false, hateoas, false, false),
            new ControllerSurfaceFlags.Classpath(false, hateoas, false, null));
    }
}
