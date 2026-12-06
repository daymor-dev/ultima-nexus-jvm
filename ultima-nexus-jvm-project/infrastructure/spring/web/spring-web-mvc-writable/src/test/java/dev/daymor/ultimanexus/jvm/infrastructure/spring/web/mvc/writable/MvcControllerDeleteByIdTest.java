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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable;

import java.util.function.Predicate;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterDeleteById;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MvcControllerDeleteById} default method delegation
 * to the input adapter.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcControllerDeleteByIdTest {

    /** Test ID value. */
    private static final int TEST_ID = 42;

    @Nested
    class DeleteByIdTests {

        @Test
        void shouldDelegateToAdapterWhenDeleteByIdCalled() {

            // Arrange
            final ResponseEntity<?> expected = ResponseEntity.status(HttpStatus.NO_CONTENT).build();
            final StubController controller = new StubController(expected);

            // Act
            final ResponseEntity<?> result = controller.deleteById(TEST_ID, null, null);

            // Assert
            assertThat(result).isSameAs(expected);
        }
    }

    /**
     * Stub controller for testing the default method.
     */
    private static final class StubController
        implements MvcControllerDeleteById<Integer, Integer, String, TestIdentifiable<Integer>> {

        /** The response to return. */
        private final ResponseEntity<?> response;

        StubController(final ResponseEntity<?> response) {

            this.response = response;
        }

        @Override
        public
            InputAdapterDeleteById<Integer, Integer, TestIdentifiable<Integer>, ResponseEntity<?>>
            getInputAdapterDeleteById() {

            return new StubInputAdapterDeleteById(response);
        }
    }

    /**
     * Stub adapter that returns a fixed response.
     */
    private static final class StubInputAdapterDeleteById
        implements InputAdapterDeleteById<Integer, Integer, TestIdentifiable<Integer>, ResponseEntity<?>> {

        /** The response to return. */
        private final ResponseEntity<?> response;

        StubInputAdapterDeleteById(final ResponseEntity<?> response) {

            this.response = response;
        }

        @Override
        public InputPortDeleteById<Integer, TestIdentifiable<Integer>> getInputPortDeleteById() {

            return null;
        }

        @Override
        public Adaptable<Integer, Integer, ResponseEntity<?>> deleteByIdInputAdapters() {

            return null;
        }

        @Override
        public Adaptable<Void, ResponseEntity<?>, ResponseEntity<?>> deleteByIdOutputAdapters() {

            return null;
        }

        @Override
        public ResponseEntity<?> deleteById(final Integer id, final Predicate<VersionSnapshot> precondition) {

            return response;
        }
    }
}
