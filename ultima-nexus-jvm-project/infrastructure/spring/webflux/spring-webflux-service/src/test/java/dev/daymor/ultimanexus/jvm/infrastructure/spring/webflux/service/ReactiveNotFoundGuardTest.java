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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortExistsById;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveNotFoundGuard}, which is what makes a reactive write to an id the
 * store does not hold a {@code 404} rather than a silent create or a hollow success.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveNotFoundGuardTest {

    /** The id every scenario addresses. */
    private static final int ID = 1;

    /** The value a successful write emits, so a pass-through is visible. */
    private static final String WRITTEN = "written";

    private static ReactiveInputPortExistsById<Integer> existence(final boolean present) {

        return () -> id -> JdkFlowAdapter.publisherToFlowPublisher(Mono.just(present));
    }

    @Test
    void shouldRunTheWriteWhenTheRowExists() {

        // Arrange
        final Flow.Publisher<String> write = JdkFlowAdapter.publisherToFlowPublisher(Mono.just(WRITTEN));

        // Act
        final Flow.Publisher<String> guarded
            = ReactiveNotFoundGuard.whenPresent(existence(true), String.class, ID, () -> write);

        // Assert
        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(guarded)).expectNext(WRITTEN).verifyComplete();
    }

    @Test
    void shouldFailWithNotFoundWhenTheRowIsAbsent() {

        // Arrange
        final Flow.Publisher<String> write = JdkFlowAdapter.publisherToFlowPublisher(Mono.just(WRITTEN));

        // Act
        final Flow.Publisher<String> guarded
            = ReactiveNotFoundGuard.whenPresent(existence(false), String.class, ID, () -> write);

        // Assert
        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(guarded)).expectError(NotFoundException.class).verify();
    }

    @Test
    void shouldNotRunTheWriteWhenTheRowIsAbsent() {

        // Arrange
        final boolean[] ran = {
            false
        };

        // Act
        final Flow.Publisher<String> guarded
            = ReactiveNotFoundGuard.whenPresent(existence(false), String.class, ID, () -> {

                ran[0] = true;
                return JdkFlowAdapter.publisherToFlowPublisher(Mono.just(WRITTEN));
            });

        // Assert
        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(guarded)).expectError(NotFoundException.class).verify();
        assertThat(ran[0]).as("the write must not reach the store for an id it does not hold").isFalse();
    }

    @Test
    void shouldPassTheReadThroughWhenTheRowExists() {

        // Arrange
        final Flow.Publisher<String> read = JdkFlowAdapter.publisherToFlowPublisher(Mono.just(WRITTEN));

        // Act
        final Flow.Publisher<String> guarded = ReactiveNotFoundGuard.orNotFound(read, String.class, ID);

        // Assert
        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(guarded)).expectNext(WRITTEN).verifyComplete();
    }

    @Test
    void shouldFailTheReadWithNotFoundWhenItFindsNothing() {

        // Arrange
        final Flow.Publisher<String> read = JdkFlowAdapter.publisherToFlowPublisher(Mono.empty());

        // Act
        final Flow.Publisher<String> guarded = ReactiveNotFoundGuard.orNotFound(read, String.class, ID);

        // Assert
        StepVerifier.create(JdkFlowAdapter.flowPublisherToFlux(guarded)).expectError(NotFoundException.class).verify();
    }
}
