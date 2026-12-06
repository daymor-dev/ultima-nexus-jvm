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

import java.util.Map;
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
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindByBusinessKey;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindByBusinessKeyOwned;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindByBusinessKey;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindByBusinessKeyOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the reactive lookup by business key, exercising the {@code Flow.Publisher}-to-Reactor bridge, the
 * caller's scope reaching the port as an argument and the HTTP status mapping without a running server.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveFindByBusinessKeyControllerTest {

    /** The key a caller looks up. */
    private static final String KEY = "ACC-1";

    /** The identity function used as a pass-through response mapper. */
    private static final Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> IDENTITY = model -> model;

    /** The row the key holds. */
    private static final TestIdentifiable<Integer> FOUND = new TestIdentifiable<>(7, "Acme");

    @Test
    void shouldReturnOkWithBodyWhenKeyIsHeld() {

        final ReactiveOutputPortFindByBusinessKey<String, TestIdentifiable<Integer>> port
            = key -> JdkFlowAdapter.publisherToFlowPublisher(Mono.just(FOUND));

        StepVerifier.create(controller(() -> port, OwnershipScope.closed()).findByBusinessKey(KEY))
            .assertNext(response -> {

                assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
                assertThat(response.getBody()).isEqualTo(FOUND);
            })
            .verifyComplete();
    }

    @Test
    void shouldReturnNotFoundWhenNoRowHoldsTheKey() {

        final ReactiveOutputPortFindByBusinessKey<String, TestIdentifiable<Integer>> port
            = key -> JdkFlowAdapter.publisherToFlowPublisher(Mono.empty());

        StepVerifier.create(controller(() -> port, OwnershipScope.closed()).findByBusinessKey(KEY))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
            .verifyComplete();
    }

    @Test
    void shouldHandTheCallersScopeToTheOwnedPortAsAnArgument() {

        final AtomicReference<OwnershipScope> seen = new AtomicReference<>();
        final ReactiveOutputPortFindByBusinessKeyOwned<String, TestIdentifiable<Integer>> port = (scope, key) -> {

            seen.set(scope);
            return JdkFlowAdapter.publisherToFlowPublisher(Mono.empty());
        };
        final ReactiveInputPortFindByBusinessKeyOwned<String, TestIdentifiable<Integer>> input = () -> port;
        final OwnershipScope alice = OwnershipScope.ownedOnly("alice");

        StepVerifier.create(controller(input, alice).findByBusinessKey(KEY))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
            .verifyComplete();
        assertThat(seen.get()).isSameAs(alice);
    }

    @Test
    void shouldAnswerCompoundKeyThroughTheReplyWithoutRoute() {

        final ReactiveOutputPortFindByBusinessKey<Map<String, Object>, TestIdentifiable<Integer>> port
            = key -> JdkFlowAdapter.publisherToFlowPublisher(Mono.just(FOUND));
        final ReactiveInputPortFindByBusinessKey<Map<String, Object>, TestIdentifiable<Integer>> input = () -> port;
        final ReactiveControllerFindByBusinessKeyReply<Map<String, Object>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> reply = new ReactiveControllerFindByBusinessKeyReply<>() {

                @Override
                public
                    ReactiveInputPortFindByBusinessKey<Map<String, Object>, TestIdentifiable<Integer>>
                    getReactiveInputPortFindByBusinessKey() {

                    return input;
                }

                @Override
                public
                    Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> findByBusinessKeyResponseMapper() {

                    return IDENTITY;
                }
            };

        StepVerifier.create(reply.businessKeyReply(Map.of("region", "EU", "code", "A1")))
            .assertNext(response -> assertThat(response.getBody()).isEqualTo(FOUND))
            .verifyComplete();
    }

    private static
        ReactiveControllerFindByBusinessKey<String, TestIdentifiable<Integer>, TestIdentifiable<Integer>> controller(
            final ReactiveInputPortFindByBusinessKey<String, TestIdentifiable<Integer>> input,
            final OwnershipScope scope) {

        return new ReactiveControllerFindByBusinessKey<>() {

            @Override
            public
                ReactiveInputPortFindByBusinessKey<String, TestIdentifiable<Integer>>
                getReactiveInputPortFindByBusinessKey() {

                return input;
            }

            @Override
            public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> findByBusinessKeyResponseMapper() {

                return IDENTITY;
            }

            @Override
            public <T> Flux<T> around(final Function<OwnershipScope, Flow.Publisher<T>> handler) {

                return ReactorFlow.toFlux(handler.apply(scope));
            }
        };
    }
}
