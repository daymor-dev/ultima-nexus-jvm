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
import java.util.function.Predicate;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.adapter.WritePreconditions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the reactive WebFlux delete controller: the status mapping and the conditional request (RFC 9110
 * section 13.1) it evaluates through the shared write precondition, without a running server.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveDeleteControllerTest {

    /** A sample identity used across the assertions. */
    private static final Integer ID = 7;

    /** The version the stored row holds. */
    private static final long STORED_VERSION = 5L;

    /** The instant the stored row was last modified. */
    private static final Instant STORED_AT = Instant.parse("2025-06-01T12:00:00Z");

    /** An If-Unmodified-Since date before the stored row's last modification: the caller's copy is stale. */
    private static final String STALE_DATE = "Wed, 01 Jan 2025 00:00:00 GMT";

    /** An If-Unmodified-Since date after the stored row's last modification: the caller's copy is current. */
    private static final String CURRENT_DATE = "Wed, 01 Jul 2026 00:00:00 GMT";

    /** An If-Match tag naming a version older than the stored one. */
    private static final String STALE_TAG = "\"4\"";

    /** An If-Match tag naming the stored version. */
    private static final String STORED_TAG = "\"5\"";

    private static <T> Flow.Publisher<T> flow(final Mono<T> mono) {

        return JdkFlowAdapter.publisherToFlowPublisher(mono);
    }

    @Test
    void shouldReturnNoContentWhenDeleteById() {

        final ReactiveOutputPortDeleteById<Integer> port = id -> flow(Mono.<Void>empty());
        final ReactiveInputPortDeleteById<Integer> input = () -> port;
        final ReactiveControllerDeleteById<Integer> controller = () -> input;

        StepVerifier.create(controller.deleteById(ID, null, null)).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
            assertThat(response.getHeaders().getCacheControl()).as("a write reply is never stored")
                .isEqualTo("no-store");
        }).verifyComplete();
    }

    @Test
    void shouldDeleteWithoutLoadingTheRowWhenTheCallerNamedNoPrecondition() {

        final ConditionalDeletePort port = new ConditionalDeletePort();

        StepVerifier.create(deleteController(port).deleteById(ID, null, null))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT))
            .verifyComplete();
        assertThat(port.unconditionalDeletes).hasValue(1);
        assertThat(port.conditionalDeletes).hasValue(0);
        StepVerifier.create(deleteController(port).deleteById(ID, " ", " "))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT))
            .verifyComplete();
        assertThat(port.conditionalDeletes).as("blank headers are no headers").hasValue(0);
    }

    @Test
    void shouldAnswerPreconditionFailedAndDeleteNothingWhenIfUnmodifiedSinceIsStale() {

        final ConditionalDeletePort port = new ConditionalDeletePort();

        StepVerifier.create(deleteController(port).deleteById(ID, null, STALE_DATE))
            .expectError(PreconditionFailedException.class)
            .verify();
        assertThat(port.unconditionalDeletes).as("a stale date must not delete").hasValue(0);
    }

    @Test
    void shouldAnswerPreconditionFailedWhenIfMatchIsStale() {

        final ConditionalDeletePort port = new ConditionalDeletePort();

        StepVerifier.create(deleteController(port).deleteById(ID, STALE_TAG, null))
            .expectError(PreconditionFailedException.class)
            .verify();
        assertThat(port.unconditionalDeletes).hasValue(0);
    }

    @Test
    void shouldDeleteWhenIfMatchNamesTheStoredVersion() {

        final ConditionalDeletePort port = new ConditionalDeletePort();

        StepVerifier.create(deleteController(port).deleteById(ID, STORED_TAG, null))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT))
            .verifyComplete();
        assertThat(port.unconditionalDeletes).hasValue(1);
    }

    @Test
    void shouldLetIfMatchDecideAloneWhenBothHeadersArePresent() {

        final ConditionalDeletePort port = new ConditionalDeletePort();

        StepVerifier.create(deleteController(port).deleteById(ID, STORED_TAG, STALE_DATE))
            .assertNext(response -> assertThat(response.getStatusCode()).as("a matching tag outranks a stale date")
                .isEqualTo(HttpStatus.NO_CONTENT))
            .verifyComplete();
        StepVerifier.create(deleteController(port).deleteById(ID, STALE_TAG, CURRENT_DATE))
            .expectError(PreconditionFailedException.class)
            .verify();
        assertThat(port.unconditionalDeletes).as("only the matching tag deleted").hasValue(1);
    }

    @Test
    void shouldFailClosedWhenTheDeleteDateIsNotAnHttpDate() {

        final ConditionalDeletePort port = new ConditionalDeletePort();

        StepVerifier.create(deleteController(port).deleteById(ID, null, "yesterday"))
            .expectError(PreconditionFailedException.class)
            .verify();
        assertThat(port.unconditionalDeletes).hasValue(0);
    }

    @Test
    void shouldRefuseWithTypedErrorWhenTheStoreCannotEvaluateConditionalDelete() {

        final ReactiveOutputPortDeleteById<Integer> port = id -> flow(Mono.<Void>empty());
        final ReactiveInputPortDeleteById<Integer> input = () -> port;
        final ReactiveControllerDeleteById<Integer> controller = () -> input;

        StepVerifier.create(controller.deleteById(ID, STORED_TAG, null))
            .expectError(PreconditionNotSupportedException.class)
            .verify();
    }

    private static ReactiveControllerDeleteById<Integer> deleteController(final ConditionalDeletePort port) {

        return new ReactiveControllerDeleteById<>() {

            @Override
            public ReactiveInputPortDeleteById<Integer> getReactiveInputPortDeleteById() {

                return port;
            }

            // What the generated controller of a versioned, audited entity does.
            @Override
            public Predicate<VersionSnapshot> buildPrecondition(final String ifMatch, final String ifUnmodifiedSince) {

                return snapshot -> WritePreconditions.passes(ifMatch, snapshot.version(), ifUnmodifiedSince,
                    snapshot.lastModifiedAt());
            }
        };
    }

    /** A port whose stored row is at {@link #STORED_VERSION} and {@link #STORED_AT}, and that counts its deletes. */
    private static final class ConditionalDeletePort implements ReactiveInputPortDeleteById<Integer> {

        /** The deletes that took no precondition, or whose precondition held. */
        private final AtomicInteger unconditionalDeletes = new AtomicInteger();

        /** The deletes that were asked with a precondition. */
        private final AtomicInteger conditionalDeletes = new AtomicInteger();

        @Override
        public ReactiveOutputPortDeleteById<Integer> getReactiveOutputPortDeleteById() {

            return id -> {

                unconditionalDeletes.incrementAndGet();

                return flow(Mono.<Void>empty());
            };
        }

        @Override
        public Flow.Publisher<Void> deleteById(
            final OwnershipScope scope, final Integer id, final Predicate<VersionSnapshot> precondition) {

            conditionalDeletes.incrementAndGet();

            if (precondition.test(new VersionSnapshot(STORED_VERSION, STORED_AT))) {

                return deleteById(id);
            }
            return flow(Mono.error(new PreconditionFailedException("stale")));
        }
    }
}
