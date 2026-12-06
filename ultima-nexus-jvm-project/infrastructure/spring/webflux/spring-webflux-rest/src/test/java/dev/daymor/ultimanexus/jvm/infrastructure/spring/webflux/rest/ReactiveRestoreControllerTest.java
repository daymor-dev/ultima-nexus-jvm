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
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindAllDeleted;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortRestoreById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllDeleted;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortRestoreById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the restore and trash reactive WebFlux controller default methods, exercising the
 * {@code Flow.Publisher}-to-Reactor bridge and the HTTP status mapping without a running server.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveRestoreControllerTest {

    /** A sample identity used across the assertions. */
    private static final Integer ID = 7;

    /** A sample entity name. */
    private static final String NAME = "Acme";

    /** The scope a request resolves for its caller. */
    private static final OwnershipScope CALLER = OwnershipScope.ownedOnly("alice");

    /** The assertion label of a scope that reached the port. */
    private static final String SCOPE_REACHED = "the request's scope, not the closed one, reached the port";

    /** Another sample entity name. */
    private static final String OTHER_NAME = "Globex";

    private static <T> Flow.Publisher<T> flow(final Mono<T> mono) {

        return JdkFlowAdapter.publisherToFlowPublisher(mono);
    }

    @Test
    void shouldAnswerNoContentAndRestoreTheIdWhenRestoreByIdSucceeds() {

        final AtomicReference<Integer> restored = new AtomicReference<>();
        final ReactiveOutputPortRestoreById<Integer> output = id -> {

            restored.set(id);
            return flow(Mono.<Void>empty());
        };

        StepVerifier.create(restoreController(output).restoreById(ID)).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(response.getBody()).isNull();
            assertThat(response.getHeaders().getCacheControl()).as("a write reply is never stored")
                .isEqualTo("no-store");
        }).verifyComplete();
        assertThat(restored).as("the id reached the output port").hasValue(ID);
    }

    @Test
    void shouldPropagateNotFoundInsteadOfNoContentWhenNoDeletedRowCarriesTheId() {

        final ReactiveOutputPortRestoreById<Integer> output
            = id -> flow(Mono.<Void>error(new NotFoundException(TestIdentifiable.class, id)));

        StepVerifier.create(restoreController(output).restoreById(ID)).expectError(NotFoundException.class).verify();
    }

    @Test
    void shouldNotRestoreBeforeTheResponseIsSubscribed() {

        final AtomicReference<Integer> restored = new AtomicReference<>();
        final ReactiveOutputPortRestoreById<Integer> output = id -> {

            restored.set(id);
            return flow(Mono.<Void>empty());
        };

        final Mono<?> response = restoreController(output).restoreById(ID);

        assertThat(restored.get()).as("assembling the response restores nothing; a subscriber does").isNull();
        StepVerifier.create(response).expectNextCount(1L).verifyComplete();
        assertThat(restored).hasValue(ID);
    }

    @Test
    void shouldStreamEveryDeletedModelMappedToTheResponseWhenListingTheTrash() {

        final TestIdentifiable<Integer> first = new TestIdentifiable<>(ID, NAME);
        final TestIdentifiable<Integer> second = new TestIdentifiable<>(ID + 1, OTHER_NAME);
        final ReactiveOutputPortFindAllDeleted<Integer, TestIdentifiable<Integer>> output
            = () -> JdkFlowAdapter.publisherToFlowPublisher(Flux.just(first, second));

        StepVerifier.create(trashController(output, TestIdentifiable::name).findAllDeleted())
            .expectNext(NAME, OTHER_NAME)
            .verifyComplete();
    }

    @Test
    void shouldCompleteWithoutElementsWhenTheTrashIsEmpty() {

        final ReactiveOutputPortFindAllDeleted<Integer, TestIdentifiable<Integer>> output
            = () -> JdkFlowAdapter.publisherToFlowPublisher(Flux.<TestIdentifiable<Integer>>empty());

        StepVerifier.create(trashController(output, TestIdentifiable::name).findAllDeleted()).verifyComplete();
    }

    @Test
    void shouldRestoreInTheScopeTheRequestResolved() {

        final AtomicReference<OwnershipScope> restoredIn = new AtomicReference<>();
        final ReactiveInputPortRestoreById<Integer> input = new ReactiveInputPortRestoreById<>() {

            @Override
            public ReactiveOutputPortRestoreById<Integer> getReactiveOutputPortRestoreById() {

                throw new AssertionError("an owned restore must take the scope-taking overload");
            }

            @Override
            public Flow.Publisher<Void> restoreById(final OwnershipScope scope, final Integer id) {

                restoredIn.set(scope);
                return flow(Mono.<Void>empty());
            }
        };
        final ReactiveControllerRestoreById<Integer> controller = new ReactiveControllerRestoreById<>() {

            @Override
            public ReactiveInputPortRestoreById<Integer> getReactiveInputPortRestoreById() {

                return input;
            }

            @Override
            public <T> Flux<T> around(final Function<OwnershipScope, Flow.Publisher<T>> handler) {

                return ReactorFlow.toFlux(handler.apply(CALLER));
            }
        };

        StepVerifier.create(controller.restoreById(ID)).expectNextCount(1L).verifyComplete();

        assertThat(restoredIn).as(SCOPE_REACHED).hasValue(CALLER);
    }

    @Test
    void shouldListTheTrashInTheScopeTheRequestResolved() {

        final AtomicReference<OwnershipScope> listedIn = new AtomicReference<>();
        final ReactiveInputPortFindAllDeleted<Integer, TestIdentifiable<Integer>> input
            = new ReactiveInputPortFindAllDeleted<>() {

                @Override
                public
                    ReactiveOutputPortFindAllDeleted<Integer, TestIdentifiable<Integer>>
                    getReactiveOutputPortFindAllDeleted() {

                    throw new AssertionError("an owned trash must take the scope-taking overload");
                }

                @Override
                public Flow.Publisher<TestIdentifiable<Integer>> findAllDeleted(final OwnershipScope scope) {

                    listedIn.set(scope);
                    return flow(Mono.just(new TestIdentifiable<>(ID, NAME)));
                }
            };
        final ReactiveControllerFindAllDeleted<Integer, TestIdentifiable<Integer>, String> controller
            = new ReactiveControllerFindAllDeleted<>() {

                @Override
                public
                    ReactiveInputPortFindAllDeleted<Integer, TestIdentifiable<Integer>>
                    getReactiveInputPortFindAllDeleted() {

                    return input;
                }

                @Override
                public Function<TestIdentifiable<Integer>, String> findAllDeletedResponseMapper() {

                    return TestIdentifiable::name;
                }

                @Override
                public <T> Flux<T> around(final Function<OwnershipScope, Flow.Publisher<T>> handler) {

                    return ReactorFlow.toFlux(handler.apply(CALLER));
                }
            };

        StepVerifier.create(controller.findAllDeleted()).expectNext(NAME).verifyComplete();

        assertThat(listedIn).as(SCOPE_REACHED).hasValue(CALLER);
    }

    private static
        ReactiveControllerRestoreById<Integer> restoreController(final ReactiveOutputPortRestoreById<Integer> output) {

        final ReactiveInputPortRestoreById<Integer> input = () -> output;

        return () -> input;
    }

    private static ReactiveControllerFindAllDeleted<Integer, TestIdentifiable<Integer>, String> trashController(
        final ReactiveOutputPortFindAllDeleted<Integer, TestIdentifiable<Integer>> output,
        final Function<TestIdentifiable<Integer>, String> mapper) {

        final ReactiveInputPortFindAllDeleted<Integer, TestIdentifiable<Integer>> input = () -> output;

        return new ReactiveControllerFindAllDeleted<>() {

            @Override
            public
                ReactiveInputPortFindAllDeleted<Integer, TestIdentifiable<Integer>>
                getReactiveInputPortFindAllDeleted() {

                return input;
            }

            @Override
            public Function<TestIdentifiable<Integer>, String> findAllDeletedResponseMapper() {

                return mapper;
            }
        };
    }
}
