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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateProjection;
import dev.daymor.ultimanexus.jvm.application.contract.filter.AggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedAggregateRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortAggregateFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortAggregateFiltered;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@link ReactiveControllerAggregateFiltered} default
 * handler, exercising the typed-record folding, the {@code Flow.Publisher}
 * bridge and the response shape without a running server.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveAggregateControllerTest {

    /** The group-by field the fixture records bind. */
    private static final String STATUS = "status";

    /** The first group the fixture port reports. */
    private static final String ACTIVE = "ACTIVE";

    /** The second group the fixture port reports. */
    private static final String INACTIVE = "INACTIVE";

    /** The name the fixture filter narrows on. */
    private static final String NAME = "Acme";

    /** The response key of the field-less row count. */
    private static final String COUNT = "count";

    /** The count every row group reports when no filter applies. */
    private static final long TOTAL = 3L;

    /** The count the single group reports when the filter narrows the rows. */
    private static final long MATCHING = 1L;

    @Test
    void shouldAnswerOkWithEveryGroupWhenNoFilterBound() {

        final ReactiveControllerAggregateFiltered<NameFilter, StatusAggregate, Integer> controller = controller();

        StepVerifier.create(controller.aggregateFiltered(new StatusAggregate(List.of(STATUS)), new NameFilter(null)))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK))
            .verifyComplete();
    }

    @Test
    void shouldCollectOneRowPerGroupWhenGrouped() {

        final ReactiveControllerAggregateFiltered<NameFilter, StatusAggregate, Integer> controller = controller();

        StepVerifier.create(controller.aggregateFiltered(new StatusAggregate(List.of(STATUS)), new NameFilter(null)))
            .assertNext(response -> assertThat(response.getBody()).extracting(row -> row.get(STATUS))
                .containsExactly(ACTIVE, INACTIVE))
            .verifyComplete();
    }

    @Test
    void shouldNarrowRowsWhenFilterBound() {

        final ReactiveControllerAggregateFiltered<NameFilter, StatusAggregate, Integer> controller = controller();

        StepVerifier.create(controller.aggregateFiltered(new StatusAggregate(List.of()), new NameFilter(NAME)))
            .assertNext(
                response -> assertThat(response.getBody()).extracting(row -> row.get(COUNT)).containsExactly(MATCHING))
            .verifyComplete();
    }

    private static ReactiveControllerAggregateFiltered<NameFilter, StatusAggregate, Integer> controller() {

        final ReactiveOutputPortAggregateFiltered<Integer> port = (aggregate, filter) -> JdkFlowAdapter
            .publisherToFlowPublisher(Flux.fromIterable(rows(aggregate, filter)));
        final ReactiveInputPortAggregateFiltered<Integer> input = () -> port;
        return () -> input;
    }

    private static
        List<Map<String, @Nullable Object>> rows(final AggregateRequest aggregate, final FilterRequest filter) {

        if (!filter.isEmpty()) {

            return List.of(Map.of(COUNT, MATCHING));
        }

        if (aggregate.groupBy().isEmpty()) {

            return List.of(Map.of(COUNT, TOTAL));
        }
        return List.of(Map.of(STATUS, ACTIVE, COUNT, TOTAL), Map.of(STATUS, INACTIVE, COUNT, TOTAL));
    }

    /**
     * A typed filter record narrowing on the name, standing in for a generated one.
     *
     * @param nameEq The name the rows must equal, or {@code null} to match every row.
     */
    private record NameFilter(@Nullable String nameEq) implements TypedFilterRequest {

        @Override
        public FilterRequest toFilterRequest() {

            if (nameEq == null) {

                return FilterRequest.empty();
            }
            return FilterRequest.of(FilterCriterion.of("name", Operator.EQ, nameEq));
        }
    }

    /**
     * A typed aggregate record counting rows per bound group, standing in for a generated one.
     *
     * @param groupBy The group-by paths bound from the query string.
     */
    private record StatusAggregate(List<String> groupBy) implements TypedAggregateRequest {

        @Override
        public AggregateRequest toAggregateRequest() {

            return AggregateRequest.of(List.of(AggregateProjection.parse("count()")), groupBy);
        }
    }
}
