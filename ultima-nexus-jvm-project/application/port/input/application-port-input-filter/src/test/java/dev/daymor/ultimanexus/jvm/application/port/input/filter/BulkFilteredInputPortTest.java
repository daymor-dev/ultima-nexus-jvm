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

package dev.daymor.ultimanexus.jvm.application.port.input.filter;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortDeleteFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortPatchFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortUpdateFiltered;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the default methods of
 * {@link InputPortUpdateFiltered}, {@link InputPortPatchFiltered},
 * and {@link InputPortDeleteFiltered} — each must forward its
 * filtered call to the wired output port and route its unfiltered
 * convenience verb through {@link FilterRequest#empty()}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkFilteredInputPortTest {

    /** Sample maximum items per bulk request. */
    private static final int MAX_ITEMS = 100;

    /** Sample maximum affected rows per filtered write. */
    private static final int MAX_AFFECTED = 10_000;

    /** Resolved safety caps reused across these tests. */
    private static final BulkLimits LIMITS = BulkLimits.of(MAX_ITEMS, MAX_AFFECTED, Map.of(), BulkSafety.OFF);

    /** Sample property name used for filter criteria. */
    private static final String STATUS_PROPERTY = "status";

    /** Sample value used by the filter criterion. */
    private static final String STATUS_VALUE = "PENDING";

    /** Sample name on the update template. */
    private static final String TEMPLATE_NAME = "tmpl";

    @Test
    void shouldDelegateFilteredUpdateToOutputPort() {

        final TestIdentifiable<UUID> template = new TestIdentifiable<>(null, TEMPLATE_NAME);
        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(STATUS_PROPERTY, Operator.EQ, STATUS_VALUE));
        final AtomicReference<Object[]> captured = new AtomicReference<>();
        final BulkResult<TestIdentifiable<UUID>> expected = BulkResult.filtered(3);
        final OutputPortUpdateFiltered<UUID, TestIdentifiable<UUID>> outputPort = (t, f, l) -> {

            captured.set(new Object[] {
                t, f, l
            });
            return expected;
        };
        final InputPortUpdateFiltered<UUID, TestIdentifiable<UUID>> port = () -> outputPort;

        assertThat(port.updateAllFiltered(template, filter, LIMITS)).isSameAs(expected);
        assertThat(captured.get()).containsExactly(template, filter, LIMITS);
    }

    @Test
    void shouldRouteUnfilteredUpdateThroughEmptyFilter() {

        final TestIdentifiable<UUID> template = new TestIdentifiable<>(null, TEMPLATE_NAME);
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final OutputPortUpdateFiltered<UUID, TestIdentifiable<UUID>> outputPort = (t, f, l) -> {

            capturedFilter.set(f);
            return BulkResult.filtered(0);
        };
        final InputPortUpdateFiltered<UUID, TestIdentifiable<UUID>> port = () -> outputPort;

        port.updateAll(template, LIMITS);

        assertThat(capturedFilter.get()).isSameAs(FilterRequest.empty());
    }

    @Test
    void shouldDelegateFilteredPatchToOutputPort() {

        final Patch patch = MergePatch.empty();
        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(STATUS_PROPERTY, Operator.EQ, STATUS_VALUE));
        final AtomicReference<Object[]> captured = new AtomicReference<>();
        final BulkResult<TestIdentifiable<UUID>> expected = BulkResult.filtered(2);
        final OutputPortPatchFiltered<UUID, TestIdentifiable<UUID>> outputPort = (p, f, l) -> {

            captured.set(new Object[] {
                p, f, l
            });
            return expected;
        };
        final InputPortPatchFiltered<UUID, TestIdentifiable<UUID>> port = () -> outputPort;

        assertThat(port.patchAllFiltered(patch, filter, LIMITS)).isSameAs(expected);
        assertThat(captured.get()).containsExactly(patch, filter, LIMITS);
    }

    @Test
    void shouldRouteUnfilteredPatchThroughEmptyFilter() {

        final Patch patch = MergePatch.empty();
        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final OutputPortPatchFiltered<UUID, TestIdentifiable<UUID>> outputPort = (p, f, l) -> {

            capturedFilter.set(f);
            return BulkResult.filtered(0);
        };
        final InputPortPatchFiltered<UUID, TestIdentifiable<UUID>> port = () -> outputPort;

        port.patchAll(patch, LIMITS);

        assertThat(capturedFilter.get()).isSameAs(FilterRequest.empty());
    }

    @Test
    void shouldDelegateFilteredDeleteToOutputPort() {

        final FilterRequest filter = FilterRequest.of(FilterCriterion.of(STATUS_PROPERTY, Operator.EQ, STATUS_VALUE));
        final AtomicReference<Object[]> captured = new AtomicReference<>();
        final BulkResult<UUID> expected = BulkResult.filtered(5);
        final OutputPortDeleteFiltered<UUID> outputPort = (f, l) -> {

            captured.set(new Object[] {
                f, l
            });
            return expected;
        };
        final InputPortDeleteFiltered<UUID> port = () -> outputPort;

        assertThat(port.deleteAllFiltered(filter, LIMITS)).isSameAs(expected);
        assertThat(captured.get()).containsExactly(filter, LIMITS);
    }

    @Test
    void shouldRouteUnfilteredDeleteThroughEmptyFilter() {

        final AtomicReference<FilterRequest> capturedFilter = new AtomicReference<>();
        final OutputPortDeleteFiltered<UUID> outputPort = (f, l) -> {

            capturedFilter.set(f);
            return BulkResult.filtered(0);
        };
        final InputPortDeleteFiltered<UUID> port = () -> outputPort;

        port.deleteAll(LIMITS);

        assertThat(capturedFilter.get()).isSameAs(FilterRequest.empty());
    }
}
