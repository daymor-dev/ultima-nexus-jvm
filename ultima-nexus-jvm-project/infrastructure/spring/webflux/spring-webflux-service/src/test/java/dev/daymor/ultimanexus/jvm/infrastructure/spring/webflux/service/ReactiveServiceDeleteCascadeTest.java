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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveServiceDeleteCascade} as {@link ReactiveServiceDeleteById} consults it: the
 * delete runs inside the cascade, and never for an id that addresses no row.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceDeleteCascadeTest {

    /** The id the fixtures delete. */
    private static final Integer ID = 7;

    /** The step the cascade records before the row delete. */
    private static final String CASCADE = "cascade";

    /** The step the cascade records after the row delete. */
    private static final String FILES = "files";

    /** The step the row delete records. */
    private static final String DELETE = "delete";

    @Test
    void shouldRunTheDeleteInsideTheCascade() {

        // Arrange
        final List<String> steps = new ArrayList<>();
        final CascadingService service = new CascadingService(true, steps);

        // Act / Assert
        StepVerifier.create(ReactorFlow.toMono(service.deleteById(ID))).verifyComplete();
        assertThat(steps).containsExactly(CASCADE, DELETE, FILES);
    }

    @Test
    void shouldNotEnterTheCascadeWhenTheRowIsAbsent() {

        // Arrange
        final List<String> steps = new ArrayList<>();
        final CascadingService service = new CascadingService(false, steps);

        // Act / Assert
        StepVerifier.create(ReactorFlow.toMono(service.deleteById(ID))).expectError(NotFoundException.class).verify();
        assertThat(steps).isEmpty();
    }

    @Test
    void shouldOnlyDeleteByDefault() {

        // Arrange
        final List<String> steps = new ArrayList<>();
        final PlainService service = new PlainService(steps);

        // Act / Assert
        StepVerifier.create(ReactorFlow.toMono(service.deleteById(ID))).verifyComplete();
        assertThat(steps).containsExactly(DELETE);
    }

    /** A service that does nothing beyond the delete. */
    private static class PlainService implements ReactiveServiceDeleteById<Integer, TestIdentifiable<Integer>> {

        /** Where the steps are recorded. */
        private final List<String> steps;

        PlainService(final List<String> steps) {

            this.steps = steps;
        }

        @Override
        public ReactiveOutputPortDeleteById<Integer> getReactiveOutputPortDeleteById() {

            return id -> ReactorFlow.toFlow(Mono.fromRunnable(() -> steps.add(DELETE)));
        }

        @Override
        public ReactiveOutputPortExistsById<Integer> getReactiveOutputPortExistsById() {

            return id -> ReactorFlow.toFlow(Mono.just(true));
        }

        @Override
        public ReactiveWriteTransaction getWriteTransaction() {

            return new ReactiveWriteTransaction(null);
        }

        @Override
        @SuppressWarnings("unchecked")
        public Class<TestIdentifiable<Integer>> getModelClass() {

            return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
        }
    }

    /** A service whose cascade brackets the delete with the work of the files. */
    private static final class CascadingService extends PlainService {

        /** Whether the row exists. */
        private final boolean present;

        /** Where the steps are recorded. */
        private final List<String> record;

        CascadingService(final boolean present, final List<String> steps) {

            super(steps);
            this.present = present;
            this.record = steps;
        }

        @Override
        public ReactiveOutputPortExistsById<Integer> getReactiveOutputPortExistsById() {

            return id -> ReactorFlow.toFlow(Mono.just(present));
        }

        @Override
        public Flow.Publisher<Void> cascadeDelete(final Integer id, final Supplier<Flow.Publisher<Void>> delete) {

            return ReactorFlow.toFlow(Mono.fromRunnable(() -> record.add(CASCADE))
                .then(ReactorFlow.toMono(delete.get()))
                .then(Mono.fromRunnable(() -> record.add(FILES))));
        }
    }
}
