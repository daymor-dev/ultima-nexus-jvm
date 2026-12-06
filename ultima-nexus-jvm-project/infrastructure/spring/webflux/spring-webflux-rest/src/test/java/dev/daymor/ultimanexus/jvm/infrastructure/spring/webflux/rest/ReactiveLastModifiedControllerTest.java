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
import java.time.temporal.ChronoUnit;
import java.util.concurrent.Flow;
import java.util.function.Function;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortFindById;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the {@code Last-Modified} the reactive read and replace controllers publish for an audited model.
 *
 * <p>
 * The reactive stack carries the stored entity as its model, so the controller reads the last-modification instant
 * off it through a hook the generated controller of an {@code auditable = true} entity overrides, exactly as it reads
 * the version for the {@code ETag}. A model with no instant publishes no header.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveLastModifiedControllerTest {

    /** A sample identity used across the assertions. */
    private static final Integer ID = 7;

    /** The version the versioned and audited controller reports. */
    private static final long STORED_VERSION = 5L;

    /** The instant the audited controllers report, with a part of a second the header cannot carry. */
    private static final Instant MODIFIED = Instant.parse("2026-10-25T05:30:15.789Z");

    /** The model every port answers. */
    private static final TestIdentifiable<Integer> MODEL = new TestIdentifiable<>(ID, "Acme");

    /** The identity function used as a pass-through mapper. */
    private static final Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> IDENTITY = model -> model;

    @Test
    void shouldPublishTheModelLastModifiedInstantTruncatedToTheSecondWhenFindByIdExists() {

        final ReactiveControllerFindById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>> controller
            = new FindController(true);

        StepVerifier.create(controller.findById(ID)).assertNext(response -> {

            assertThat(response.getHeaders().getLastModified())
                .isEqualTo(MODIFIED.truncatedTo(ChronoUnit.SECONDS).toEpochMilli());
            assertThat(response.getHeaders().getETag()).as("an audited model with no version has no ETag").isNull();
        }).verifyComplete();
    }

    @Test
    void shouldPublishNoLastModifiedWhenTheFoundModelCarriesNone() {

        final ReactiveControllerFindById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>> controller
            = new FindController(false);

        StepVerifier.create(controller.findById(ID))
            .assertNext(
                response -> assertThat(response.getHeaders().containsHeader(HttpHeaders.LAST_MODIFIED)).isFalse())
            .verifyComplete();
    }

    @Test
    void shouldPublishTheModelLastModifiedInstantTogetherWithItsVersionWhenUpdatingAuditedModel() {

        final ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> controller = new UpdateController(true);

        StepVerifier.create(controller.updateById(ID, MODEL, null, null)).assertNext(response -> {

            assertThat(response.getHeaders().getETag()).isEqualTo("\"" + STORED_VERSION + "\"");
            assertThat(response.getHeaders().getLastModified())
                .isEqualTo(MODIFIED.truncatedTo(ChronoUnit.SECONDS).toEpochMilli());
        }).verifyComplete();
    }

    @Test
    void shouldPublishNoLastModifiedWhenUpdatingModelThatCarriesNone() {

        final ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> controller = new UpdateController(false);

        StepVerifier.create(controller.updateById(ID, MODEL, null, null))
            .assertNext(
                response -> assertThat(response.getHeaders().containsHeader(HttpHeaders.LAST_MODIFIED)).isFalse())
            .verifyComplete();
    }

    private static <T> Flow.Publisher<T> flow(final Mono<T> mono) {

        return JdkFlowAdapter.publisherToFlowPublisher(mono);
    }

    /** A read controller whose model stores a last-modification instant when {@code audited}. */
    private static final class FindController
        implements ReactiveControllerFindById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>> {

        /** Whether the model reports its last-modification instant. */
        private final boolean audited;

        FindController(final boolean auditedModel) {

            this.audited = auditedModel;
        }

        @Override
        public ReactiveInputPortFindById<Integer, TestIdentifiable<Integer>> getReactiveInputPortFindById() {

            return () -> id -> flow(Mono.just(MODEL));
        }

        @Override
        public Function<TestIdentifiable<Integer>, TestIdentifiable<Integer>> findByIdResponseMapper() {

            return IDENTITY;
        }

        @Override
        public Instant lastModifiedOf(final TestIdentifiable<Integer> model) {

            if (audited) {

                return MODIFIED;
            }
            return ReactiveControllerFindById.super.lastModifiedOf(model);
        }
    }

    /** A replace controller whose model stores a version and, when {@code audited}, a last-modification instant. */
    private static final class UpdateController
        implements ReactiveControllerUpdateById<Integer, TestIdentifiable<Integer>, TestIdentifiable<Integer>,
            TestIdentifiable<Integer>> {

        /** Whether the model reports its last-modification instant. */
        private final boolean audited;

        UpdateController(final boolean auditedModel) {

            this.audited = auditedModel;
        }

        @Override
        public ReactiveInputPortUpdateById<Integer, TestIdentifiable<Integer>> getReactiveInputPortUpdateById() {

            return () -> (id, model) -> flow(Mono.just(MODEL));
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

        @Override
        public Instant writtenLastModifiedOf(final TestIdentifiable<Integer> model) {

            if (audited) {

                return MODIFIED;
            }
            return ReactiveControllerUpdateById.super.writtenLastModifiedOf(model);
        }
    }
}
