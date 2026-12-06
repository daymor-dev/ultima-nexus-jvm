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

package dev.daymor.ultimanexus.jvm.adapter.output.filter;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the predicate-driven bulk-write output adapters
 * {@link OutputAdapterUpdateFiltered}, {@link OutputAdapterPatchFiltered},
 * and {@link OutputAdapterDeleteFiltered}: each delegates to its
 * data-source method and surfaces the affected-row count.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutputAdapterFilteredWriteTest {

    /** Sample maximum items per bulk request. */
    private static final int MAX_ITEMS = 100;

    /** Sample maximum affected rows per bulk request. */
    private static final int MAX_AFFECTED = 10_000;

    /** Resolved safety caps reused across these tests. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    /** Affected-row count returned by the stub data source. */
    private static final int AFFECTED = 4;

    /** Sample template name. */
    private static final String NAME = "Acme";

    @Test
    void shouldTranslateTemplateAndSurfaceAffectedCountOnUpdate() {

        final FilterRequest filter = FilterRequest.empty();
        final AtomicReference<TestIdentifiable<UUID>> capturedTemplate = new AtomicReference<>();
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final OutputAdapterUpdateFiltered<UUID, UUID, TestIdentifiable<UUID>, TestIdentifiable<UUID>> adapter
            = new OutputAdapterUpdateFiltered<>() {

                @Override
                public BulkResult<TestIdentifiable<UUID>> updateSourceFiltered(
                    final TestIdentifiable<UUID> template, final FilterRequest predicate, final BulkLimits limits) {

                    capturedTemplate.set(template);
                    capturedFilter.set(predicate);
                    return BulkResult.filtered(AFFECTED);
                }

                @Override
                public
                    Adaptable<TestIdentifiable<UUID>, TestIdentifiable<UUID>, BulkResult<TestIdentifiable<UUID>>>
                    updateFilteredTemplateAdapters() {

                    return Adaptable.identity();
                }
            };

        final BulkResult<TestIdentifiable<UUID>> result
            = adapter.updateAllFiltered(new TestIdentifiable<>(null, NAME), filter, LIMITS);

        assertThat(result.affectedRows()).isEqualTo(AFFECTED);
        assertThat(capturedTemplate.get().name()).isEqualTo(NAME);
        assertThat(capturedFilter.get()).isSameAs(filter);
    }

    @Test
    void shouldSurfaceAffectedCountOnPatch() {

        final FilterRequest filter = FilterRequest.empty();
        final Patch patch = MergePatch.empty();
        final AtomicReference<Patch> capturedPatch = new AtomicReference<>();
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final OutputAdapterPatchFiltered<UUID, UUID, TestIdentifiable<UUID>, TestIdentifiable<UUID>> adapter
            = (document, predicate, limits) -> {

                capturedPatch.set(document);
                capturedFilter.set(predicate);
                return BulkResult.filtered(AFFECTED);
            };

        final BulkResult<TestIdentifiable<UUID>> result = adapter.patchAllFiltered(patch, filter, LIMITS);

        assertThat(result.affectedRows()).isEqualTo(AFFECTED);
        assertThat(capturedPatch.get()).isSameAs(patch);
        assertThat(capturedFilter.get()).isSameAs(filter);
    }

    @Test
    void shouldSurfaceAffectedCountOnDelete() {

        final FilterRequest filter = FilterRequest.empty();
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final OutputAdapterDeleteFiltered<UUID> adapter = (predicate, limits) -> {

            capturedFilter.set(predicate);
            return BulkResult.filtered(AFFECTED);
        };

        final BulkResult<UUID> result = adapter.deleteAllFiltered(filter, LIMITS);

        assertThat(result.affectedRows()).isEqualTo(AFFECTED);
        assertThat(capturedFilter.get()).isSameAs(filter);
    }
}
