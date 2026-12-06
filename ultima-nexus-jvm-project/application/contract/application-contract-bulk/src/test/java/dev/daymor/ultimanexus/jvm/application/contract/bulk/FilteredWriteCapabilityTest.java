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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests verifying that the {@code updateAll} / {@code patchAll}
 * / {@code deleteAll} convenience overloads on
 * {@link BulkUpdatableFiltered}, {@link BulkPatchableFiltered}, and
 * {@link BulkDeletableFiltered} route through the filter-aware
 * primary methods with {@link FilterRequest#empty()}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FilteredWriteCapabilityTest {

    /** Sample maximum items per bulk request. */
    private static final int MAX_ITEMS = 100;

    /** Sample maximum affected rows per filtered write. */
    private static final int MAX_AFFECTED = 10_000;

    /** Resolved safety caps reused across these tests. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    /** Sample update template reused across these tests. */
    private static final TestIdentifiable<UUID> TEMPLATE = new TestIdentifiable<>(UUID.randomUUID(), "template");

    @Test
    void shouldRouteUpdateAllThroughTheFilteredOverloadWithEmptyFilter() {

        final RecordingUpdatable updatable = new RecordingUpdatable();

        updatable.updateAll(TEMPLATE, LIMITS);

        assertThat(updatable.lastFilter).isSameAs(FilterRequest.empty());
        assertThat(updatable.lastTemplate).isSameAs(TEMPLATE);
        assertThat(updatable.lastLimits).isSameAs(LIMITS);
    }

    @Test
    void shouldRoutePatchAllThroughTheFilteredOverloadWithEmptyFilter() {

        final RecordingPatchable patchable = new RecordingPatchable();
        final Patch patch = MergePatch.empty();

        patchable.patchAll(patch, LIMITS);

        assertThat(patchable.lastFilter).isSameAs(FilterRequest.empty());
        assertThat(patchable.lastPatch).isSameAs(patch);
        assertThat(patchable.lastLimits).isSameAs(LIMITS);
    }

    @Test
    void shouldRouteDeleteAllThroughTheFilteredOverloadWithEmptyFilter() {

        final RecordingDeletable deletable = new RecordingDeletable();

        deletable.deleteAll(LIMITS);

        assertThat(deletable.lastFilter).isSameAs(FilterRequest.empty());
        assertThat(deletable.lastLimits).isSameAs(LIMITS);
    }

    /** A {@link BulkUpdatableFiltered} that records its last filter-aware call. */
    private static final class RecordingUpdatable implements BulkUpdatableFiltered<UUID, TestIdentifiable<UUID>> {

        /** The filter passed to the most recent filter-aware call. */
        private FilterRequest lastFilter;

        /** The limits passed to the most recent filter-aware call. */
        private BulkLimits lastLimits;

        /** The template passed to the most recent {@code updateAllFiltered} call. */
        private TestIdentifiable<UUID> lastTemplate;

        @Override
        public BulkResult<TestIdentifiable<UUID>> updateAllFiltered(
            final TestIdentifiable<UUID> template, final FilterRequest filter, final BulkLimits limits) {

            this.lastTemplate = template;
            this.lastFilter = filter;
            this.lastLimits = limits;
            return BulkResult.filtered(0);
        }
    }

    /** A {@link BulkPatchableFiltered} that records its last filter-aware call. */
    private static final class RecordingPatchable implements BulkPatchableFiltered<UUID, TestIdentifiable<UUID>> {

        /** The filter passed to the most recent filter-aware call. */
        private FilterRequest lastFilter;

        /** The limits passed to the most recent filter-aware call. */
        private BulkLimits lastLimits;

        /** The patch passed to the most recent {@code patchAllFiltered} call. */
        private Patch lastPatch;

        @Override
        public BulkResult<TestIdentifiable<UUID>> patchAllFiltered(
            final Patch patch, final FilterRequest filter, final BulkLimits limits) {

            this.lastPatch = patch;
            this.lastFilter = filter;
            this.lastLimits = limits;
            return BulkResult.filtered(0);
        }
    }

    /** A {@link BulkDeletableFiltered} that records its last filter-aware call. */
    private static final class RecordingDeletable implements BulkDeletableFiltered<UUID> {

        /** The filter passed to the most recent filter-aware call. */
        private FilterRequest lastFilter;

        /** The limits passed to the most recent filter-aware call. */
        private BulkLimits lastLimits;

        @Override
        public BulkResult<UUID> deleteAllFiltered(final FilterRequest filter, final BulkLimits limits) {

            this.lastFilter = filter;
            this.lastLimits = limits;
            return BulkResult.filtered(0);
        }
    }
}
