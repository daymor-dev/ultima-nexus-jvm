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

import java.util.concurrent.Flow;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.Operator;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterCriterion;
import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.filter.TypedFilterRequest;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortCountFiltered;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortCountFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllFiltered;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the read-side reactive WebFlux controller default methods,
 * exercising the {@code Flow.Publisher}-to-Reactor bridge and the HTTP
 * status mapping without a running server.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveReadControllerTest {

    /** A sample identity used across the assertions. */
    private static final Integer ID = 7;

    /** A sample entity name. */
    private static final String NAME = "Acme";

    /** A sample total-count value. */
    private static final long TOTAL = 3L;

    /** A sample count of the rows matching a filter. */
    private static final long MATCHING = 1L;

    /** The identity function used as a pass-through response mapper. */
    private static final Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> IDENTITY = model -> model;

    private static <T> Flow.Publisher<T> flow(final Mono<T> mono) {

        return JdkFlowAdapter.publisherToFlowPublisher(mono);
    }

    private static <T> Flow.Publisher<T> flow(final Flux<T> flux) {

        return JdkFlowAdapter.publisherToFlowPublisher(flux);
    }

    @Test
    void shouldReturnOkWithBodyWhenFindByIdExists() {

        final TestIdentifiable<Integer> found = new TestIdentifiable<>(ID, NAME);
        final ReactiveOutputPortFindById<Integer, TestIdentifiable<Integer>> port = id -> flow(Mono.just(found));
        final ReactiveControllerFindById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>> controller
            = findByIdController(() -> port);

        StepVerifier.create(controller.findById(ID)).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isEqualTo(found);
        }).verifyComplete();
    }

    @Test
    void shouldReturnNotFoundWhenFindByIdAbsent() {

        final ReactiveOutputPortFindById<Integer, TestIdentifiable<Integer>> port = id -> flow(Mono.empty());
        final ReactiveControllerFindById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>> controller
            = findByIdController(() -> port);

        StepVerifier.create(controller.findById(ID))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
            .verifyComplete();
    }

    @Test
    void shouldReturnOkWhenExistsByIdTrue() {

        final ReactiveOutputPortExistsById<Integer> port = id -> flow(Mono.just(Boolean.TRUE));
        final ReactiveInputPortExistsById<Integer> input = () -> port;
        final ReactiveControllerExistsById<Integer> controller = () -> input;

        StepVerifier.create(controller.existsById(ID))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK))
            .verifyComplete();
    }

    @Test
    void shouldReturnNotFoundWhenExistsByIdFalse() {

        final ReactiveOutputPortExistsById<Integer> port = id -> flow(Mono.just(Boolean.FALSE));
        final ReactiveInputPortExistsById<Integer> input = () -> port;
        final ReactiveControllerExistsById<Integer> controller = () -> input;

        StepVerifier.create(controller.existsById(ID))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
            .verifyComplete();
    }

    @Test
    void shouldStreamMappedElementsWhenFindAll() {

        final TestIdentifiable<Integer> first = new TestIdentifiable<>(1, "A");
        final TestIdentifiable<Integer> second = new TestIdentifiable<>(2, "B");
        final ReactiveOutputPortFindAllFiltered<Integer, TestIdentifiable<Integer>> port
            = (filter, query) -> flow(Flux.just(first, second));
        final ReactiveControllerFindAll<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>> controller
            = findAllController(() -> port);

        StepVerifier.create(controller.findAll(1L, ReactiveControllerFindAll.DEFAULT_PAGE_SIZE))
            .expectNext(first)
            .expectNext(second)
            .verifyComplete();
    }

    @Test
    void shouldReturnOkWithTotalWhenCountBindsNoFilter() {

        final ReactiveControllerCountFiltered<NameFilter, Integer> controller = countController();

        StepVerifier.create(controller.count(new NameFilter(null))).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isEqualTo(TOTAL);
        }).verifyComplete();
    }

    @Test
    void shouldCountOnlyMatchingRowsWhenCountBindsFilter() {

        final ReactiveControllerCountFiltered<NameFilter, Integer> controller = countController();

        StepVerifier.create(controller.count(new NameFilter(NAME)))
            .assertNext(response -> assertThat(response.getBody()).isEqualTo(MATCHING))
            .verifyComplete();
    }

    private static ReactiveControllerCountFiltered<NameFilter, Integer> countController() {

        final ReactiveOutputPortCountFiltered<Integer> port = new ReactiveOutputPortCountFiltered<>() {

            @Override
            public Flow.Publisher<Long> count() {

                return flow(Mono.just(TOTAL));
            }

            @Override
            public Flow.Publisher<Long> count(final FilterRequest filter) {

                if (filter.isEmpty()) {

                    return flow(Mono.just(TOTAL));
                }
                return flow(Mono.just(MATCHING));
            }
        };
        final ReactiveInputPortCountFiltered<Integer> input = () -> port;
        return () -> input;
    }

    private static
        ReactiveControllerFindById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>>
        findByIdController(final ReactiveInputPortFindById<Integer, TestIdentifiable<Integer>> port) {

        return new ReactiveControllerFindById<>() {

            @Override
            public ReactiveInputPortFindById<Integer, TestIdentifiable<Integer>> getReactiveInputPortFindById() {

                return port;
            }

            @Override
            public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> findByIdResponseMapper() {

                return IDENTITY;
            }
        };
    }

    private static
        ReactiveControllerFindAll<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>>
        findAllController(final ReactiveInputPortFindAllFiltered<Integer, TestIdentifiable<Integer>> port) {

        return new ReactiveControllerFindAll<>() {

            @Override
            public
                ReactiveInputPortFindAllFiltered<Integer, TestIdentifiable<Integer>>
                getReactiveInputPortFindAllFiltered() {

                return port;
            }

            @Override
            public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> findAllResponseMapper() {

                return IDENTITY;
            }
        };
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
}
