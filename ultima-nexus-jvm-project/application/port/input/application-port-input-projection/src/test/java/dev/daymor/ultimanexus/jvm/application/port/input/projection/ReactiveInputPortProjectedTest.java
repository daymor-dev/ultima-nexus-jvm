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

import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.ReactiveOutputPortFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.ReactiveOutputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the delegation of the reactive projected input ports: the caller's scope reaches the output port
 * unchanged.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveInputPortProjectedTest {

    /** The id looked up. */
    private static final int ID = 7;

    /** The owner of the scope under test. */
    private static final String OWNER = "alice";

    /** The scope handed to the port. */
    private final OwnershipScope scope = OwnershipScope.ownedOnly(OWNER);

    @Test
    void shouldHandOverTheScopeAndTheIdWhenFindingOneProjection() {

        final Flow.Publisher<TestSummary> answer = subscriber -> silent();
        final OwnershipScope[] seenScope = new OwnershipScope[1];
        final Integer[] seenId = new Integer[1];
        final ReactiveInputPortFindByIdProjected<Integer, TestIdentifiable<Integer>, TestSummary> port
            = () -> (ReactiveOutputPortFindByIdProjected<Integer, TestIdentifiable<Integer>,
                TestSummary>) (given, id) -> {

                    seenScope[0] = given;
                    seenId[0] = id;
                    return answer;
                };

        final Flow.Publisher<TestSummary> result = port.findByIdProjected(scope, ID);

        assertThat(result).isSameAs(answer);
        assertThat(seenScope[0]).isSameAs(scope);
        assertThat(seenId[0]).isEqualTo(ID);
    }

    @Test
    void shouldHandOverTheScopeAndFilterWhenFindingFilteredPage() {

        final Flow.Publisher<Page<TestSummary>> answer = subscriber -> silent();
        final OwnershipScope[] seenScope = new OwnershipScope[1];
        final FilterRequest filter = FilterRequest.empty();
        final FindAllQuery<TestIdentifiable<Integer>> query
            = FindAllQuery.of(new OffsetPageRequest(1, 1, false), Order.unsorted());
        final ReactiveInputPortFindAllFilteredProjected<Integer, TestIdentifiable<Integer>, TestSummary> port
            = () -> new RecordingFilteredPort(answer, seenScope);

        final Flow.Publisher<Page<TestSummary>> result = port.findAllProjected(scope, filter, query);

        assertThat(result).isSameAs(answer);
        assertThat(seenScope[0]).isSameAs(scope);
    }

    private static void silent() {

        // A publisher whose identity is all the tests compare.
    }

    /**
     * An output port answering every page with one publisher and remembering the scope it was asked in.
     *
     * @param answer    the publisher every call returns.
     * @param seenScope the cell the scope of the last call is written to.
     */
    private record RecordingFilteredPort(Flow.Publisher<Page<TestSummary>> answer, OwnershipScope[] seenScope)
        implements ReactiveOutputPortFindAllFilteredProjected<Integer, TestIdentifiable<Integer>, TestSummary> {

        @Override
        public Flow.Publisher<Page<TestSummary>> findAllProjected(
            final OwnershipScope scope, final FindAllQuery<TestIdentifiable<Integer>> query) {

            seenScope[0] = scope;
            return answer;
        }

        @Override
        public Flow.Publisher<Page<TestSummary>> findAllProjected(
            final OwnershipScope scope, final FilterRequest filter,
            final FindAllQuery<TestIdentifiable<Integer>> query) {

            seenScope[0] = scope;
            return answer;
        }
    }

    /**
     * Minimal projection record viewing {@link TestIdentifiable}.
     *
     * @param id The entity identifier.
     */
    private record TestSummary(Integer id) implements Projection<TestIdentifiable<Integer>> {

        // One-leaf scalar projection — no behaviour.
    }
}
