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

import java.time.Instant;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the write-side reactive WebFlux controller default
 * methods, exercising the {@code Flow.Publisher}-to-Reactor bridge and the
 * HTTP status mapping without a running server.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveWriteControllerTest {

    /** The reason a write reply carries {@code no-store}. */
    private static final String NEVER_STORED = "a write reply is never stored";

    /** The directive every write reply carries. */
    private static final String NO_STORE = "no-store";

    /** A sample identity used across the assertions. */
    private static final Integer ID = 7;

    /** The failure message of a write that lost the race. */
    private static final String MOVED = "moved";

    /** The version the versioned test controller reports. */
    private static final long STORED_VERSION = 5L;

    /** The instant the stored row was last modified. */
    private static final Instant STORED_AT = Instant.parse("2025-06-01T12:00:00Z");

    /** An If-Unmodified-Since date before the stored row's last modification: the caller's copy is stale. */
    private static final String STALE_DATE = "Wed, 01 Jan 2025 00:00:00 GMT";

    /** An If-Unmodified-Since date after the stored row's last modification: the caller's copy is current. */
    private static final String CURRENT_DATE = "Wed, 01 Jul 2026 00:00:00 GMT";

    /** An If-Match tag naming a version older than the stored one. */
    private static final String STALE_TAG = "\"4\"";

    /** An If-Unmodified-Since value that is not an HTTP-date. */
    private static final String NOT_A_DATE = "yesterday";

    /** A sample entity name. */
    private static final String NAME = "Acme";

    /** A sample updated entity name. */
    private static final String UPDATED_NAME = "Updated";

    /** The identity function used as a pass-through mapper. */
    private static final Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> IDENTITY = model -> model;

    private static <T> Flow.Publisher<T> flow(final Mono<T> mono) {

        return JdkFlowAdapter.publisherToFlowPublisher(mono);
    }

    @Test
    void shouldReturnCreatedWhenSave() {

        final TestIdentifiable<Integer> saved = new TestIdentifiable<>(ID, NAME);
        final ReactiveOutputPortSave<TestIdentifiable<Integer>> port = model -> flow(Mono.just(saved));
        final ReactiveControllerSave<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> controller = saveController(() -> port);

        StepVerifier.create(controller.save(saved)).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            assertThat(response.getBody()).isEqualTo(saved);
            assertThat(response.getHeaders().getCacheControl()).as(NEVER_STORED).isEqualTo(NO_STORE);
        }).verifyComplete();
    }

    @Test
    void shouldReturnOkWhenUpdateByIdExists() {

        final TestIdentifiable<Integer> updated = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ReactiveOutputPortUpdateById<Integer, TestIdentifiable<Integer>> port
            = (id, model) -> flow(Mono.just(updated));
        final ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> controller = updateController(() -> port);

        StepVerifier.create(controller.updateById(ID, updated, null, null)).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isEqualTo(updated);
            assertThat(response.getHeaders().getCacheControl()).as(NEVER_STORED).isEqualTo(NO_STORE);
        }).verifyComplete();
    }

    @Test
    void shouldReplaceTheAddressedRowWhenTheBodyOmitsItsId() {

        final TestIdentifiable<Integer> bodyWithoutId = new TestIdentifiable<>(null, UPDATED_NAME);
        final TestIdentifiable<Integer> stored = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ReactiveOutputPortUpdateById<Integer, TestIdentifiable<Integer>> port
            = (id, model) -> flow(Mono.just(stored));
        final ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> controller = updateController(() -> port);

        StepVerifier.create(controller.updateById(ID, bodyWithoutId, null, null)).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isEqualTo(stored);
        }).verifyComplete();
    }

    @Test
    void shouldReturnNotFoundWhenUpdateByIdAbsent() {

        final TestIdentifiable<Integer> input = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ReactiveOutputPortUpdateById<Integer, TestIdentifiable<Integer>> port = (id, model) -> flow(Mono.empty());
        final ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> controller = updateController(() -> port);

        StepVerifier.create(controller.updateById(ID, input, null, null))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
            .verifyComplete();
    }

    @Test
    void shouldAnswerPreconditionFailedWhenTheRowMovedPastTheVersionTheCallerNamed() {

        final TestIdentifiable<Integer> input = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ReactiveOutputPortUpdateById<Integer, TestIdentifiable<Integer>> port
            = (id, model) -> flow(Mono.error(new OptimisticLockingFailureException(MOVED)));
        final ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> controller = updateController(() -> port);

        StepVerifier.create(controller.updateById(ID, input, "\"3\"", null))
            .expectError(PreconditionFailedException.class)
            .verify();
    }

    @Test
    void shouldLeaveTheLockFailureAloneWhenTheCallerNamedNoVersion() {

        final TestIdentifiable<Integer> input = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ReactiveOutputPortUpdateById<Integer, TestIdentifiable<Integer>> port
            = (id, model) -> flow(Mono.error(new OptimisticLockingFailureException(MOVED)));
        final ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> controller = updateController(() -> port);

        StepVerifier.create(controller.updateById(ID, input, null, null))
            .expectError(OptimisticLockingFailureException.class)
            .verify();
    }

    @Test
    void shouldRefuseAnIfMatchThatNamesNoVersion() {

        final TestIdentifiable<Integer> input = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ReactiveOutputPortUpdateById<Integer, TestIdentifiable<Integer>> port
            = (id, model) -> flow(Mono.just(input));
        final ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> controller = updateController(() -> port);

        assertThatThrownBy(() -> controller.updateById(ID, input, "W/\"abc\"", null))
            .isInstanceOf(PreconditionFailedException.class);
    }

    @Test
    void shouldPublishTheModelVersionAsEtagWhenUpdatingVersionedModel() {

        final TestIdentifiable<Integer> updated = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ReactiveOutputPortUpdateById<Integer, TestIdentifiable<Integer>> port
            = (id, model) -> flow(Mono.just(updated));
        final ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> controller = new VersionedUpdateController(port);

        StepVerifier.create(controller.updateById(ID, updated, STALE_TAG, null))
            .assertNext(response -> assertThat(response.getHeaders().getETag()).isEqualTo("\"5\""))
            .verifyComplete();
    }

    private static
        ReactiveControllerSave<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>, TestIdentifiable<Integer>>
        saveController(final ReactiveInputPortSave<Integer, TestIdentifiable<Integer>> port) {

        return new ReactiveControllerSave<>() {

            @Override
            public ReactiveInputPortSave<Integer, TestIdentifiable<Integer>> getReactiveInputPortSave() {

                return port;
            }

            @Override
            public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> saveRequestMapper() {

                return IDENTITY;
            }

            @Override
            public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> saveResponseMapper() {

                return IDENTITY;
            }
        };
    }

    @Test
    void shouldAnswerPreconditionFailedWhenTheNamedDateIsBeforeTheStoredLastModification() {

        final TestIdentifiable<Integer> input = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ConditionalPort port = new ConditionalPort(input);

        StepVerifier.create(updateController(port).updateById(ID, input, null, STALE_DATE))
            .expectError(PreconditionFailedException.class)
            .verify();
        assertThat(port.unconditionalWrites).as("a stale date must not reach the unconditional write").hasValue(0);
    }

    @Test
    void shouldAnswerPreconditionFailedWhenTheDateIsNotAnHttpDate() {

        final TestIdentifiable<Integer> input = new TestIdentifiable<>(ID, UPDATED_NAME);

        StepVerifier.create(updateController(new ConditionalPort(input)).updateById(ID, input, null, NOT_A_DATE))
            .expectError(PreconditionFailedException.class)
            .verify();
    }

    @Test
    void shouldWriteWhenTheNamedDateIsAfterTheStoredLastModification() {

        final TestIdentifiable<Integer> input = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ConditionalPort port = new ConditionalPort(input);

        StepVerifier.create(updateController(port).updateById(ID, input, null, CURRENT_DATE))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK))
            .verifyComplete();
    }

    @Test
    void shouldTakeTheUnconditionalWriteWhenTheCallerNamedNoDate() {

        final TestIdentifiable<Integer> input = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ConditionalPort port = new ConditionalPort(input);

        StepVerifier.create(updateController(port).updateById(ID, input, null, null))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK))
            .verifyComplete();
        assertThat(port.unconditionalWrites).hasValue(1);
    }

    // RFC 9110 sections 13.1.4 and 13.2.2: a stale If-Unmodified-Since is ignored once If-Match is present.
    @Test
    void shouldIgnoreStaleDateWhenIfMatchIsPresent() {

        final TestIdentifiable<Integer> input = new TestIdentifiable<>(ID, UPDATED_NAME);
        final ConditionalPort port = new ConditionalPort(input);

        StepVerifier.create(updateController(port).updateById(ID, input, STALE_TAG, STALE_DATE))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK))
            .verifyComplete();
        assertThat(port.unconditionalWrites).as("the date was ignored, so the write took no precondition").hasValue(1);
    }

    @Test
    void shouldIgnoreMalformedDateWhenIfMatchIsPresent() {

        final TestIdentifiable<Integer> input = new TestIdentifiable<>(ID, UPDATED_NAME);

        StepVerifier.create(updateController(new ConditionalPort(input)).updateById(ID, input, STALE_TAG, NOT_A_DATE))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK))
            .verifyComplete();
    }

    private static
        ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>>
        updateController(final ReactiveInputPortUpdateById<Integer, TestIdentifiable<Integer>> port) {

        return new ReactiveControllerUpdateById<>() {

            @Override
            public ReactiveInputPortUpdateById<Integer, TestIdentifiable<Integer>> getReactiveInputPortUpdateById() {

                return port;
            }

            @Override
            public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> updateRequestMapper() {

                return IDENTITY;
            }

            @Override
            public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> updateResponseMapper() {

                return IDENTITY;
            }
        };
    }

    /** A controller whose model stores a version, as the generated controller of a versioned entity does. */
    private static final class VersionedUpdateController
        implements ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> {

        /** The port the controller writes through. */
        private final ReactiveOutputPortUpdateById<Integer, TestIdentifiable<Integer>> port;

        VersionedUpdateController(final ReactiveOutputPortUpdateById<Integer, TestIdentifiable<Integer>> outputPort) {

            this.port = outputPort;
        }

        @Override
        public ReactiveInputPortUpdateById<Integer, TestIdentifiable<Integer>> getReactiveInputPortUpdateById() {

            return () -> port;
        }

        @Override
        public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> updateRequestMapper() {

            return IDENTITY;
        }

        @Override
        public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> updateResponseMapper() {

            return IDENTITY;
        }

        @Override
        public Long writtenVersionOf(final TestIdentifiable<Integer> model) {

            return STORED_VERSION;
        }
    }

    /** A port that stores a row last modified at {@link #STORED_AT} and tests a precondition against it. */
    private static final class ConditionalPort
        implements ReactiveInputPortUpdateById<Integer, TestIdentifiable<Integer>> {

        /** The writes that took no precondition. */
        private final AtomicInteger unconditionalWrites = new AtomicInteger();

        /** The row a write answers with. */
        private final TestIdentifiable<Integer> written;

        ConditionalPort(final TestIdentifiable<Integer> row) {

            this.written = row;
        }

        @Override
        public ReactiveOutputPortUpdateById<Integer, TestIdentifiable<Integer>> getReactiveOutputPortUpdateById() {

            return (id, model) -> {

                unconditionalWrites.incrementAndGet();

                return flow(Mono.just(written));
            };
        }

        @Override
        public Flow.Publisher<TestIdentifiable<Integer>> updateById(
            final OwnershipScope scope, final Integer id, final TestIdentifiable<Integer> model,
            final Predicate<VersionSnapshot> precondition) {

            if (precondition.test(new VersionSnapshot(null, STORED_AT))) {

                return flow(Mono.just(written));
            }
            return flow(Mono.error(new PreconditionFailedException("stale")));
        }
    }
}
