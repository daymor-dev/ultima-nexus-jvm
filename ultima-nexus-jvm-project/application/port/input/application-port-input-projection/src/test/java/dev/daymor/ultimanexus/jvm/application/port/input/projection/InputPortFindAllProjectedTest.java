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

package dev.daymor.ultimanexus.jvm.application.port.input.projection;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.pagination.FetchPlan;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPage;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.PageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.OutputPortFindAllProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link InputPortFindAllProjected} delegation.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortFindAllProjectedTest {

    /** Page size used throughout these tests. */
    private static final int PAGE_SIZE = 10;

    /** Sample projection identifier. */
    private static final int SUMMARY_ID = 7;

    @Test
    void shouldDelegateToOutputPortAndReturnTheBackingPageUnchanged() {

        final FindAllQuery<TestIdentifiable<Integer>> query
            = new FindAllQuery<>(PageRequest.ofSize(PAGE_SIZE), Order.unsorted(), FetchPlan.empty());
        final TestSummary summary = new TestSummary(SUMMARY_ID);
        final Page<TestSummary> expected = OffsetPage.of(List.of(summary), query.request());
        final AtomicReference<FindAllQuery<TestIdentifiable<Integer>>> captured = new AtomicReference<>();
        final OutputPortFindAllProjected<Integer, TestIdentifiable<Integer>, TestSummary> outputPort = received -> {

            captured.set(received);
            return expected;
        };
        final InputPortFindAllProjected<Integer, TestIdentifiable<Integer>, TestSummary> port = () -> outputPort;

        final Page<TestSummary> actual = port.findAllProjected(query);

        assertThat(actual).isSameAs(expected);
        assertThat(captured.get()).isSameAs(query);
        assertThat(actual.content()).containsExactly(summary);
    }

    /**
     * Minimal scalar projection record viewing
     * {@link TestIdentifiable}.
     *
     * @param id The entity identifier.
     */
    private record TestSummary(Integer id) implements Projection<TestIdentifiable<Integer>> {

        // One-leaf scalar projection — no behaviour.
    }
}
