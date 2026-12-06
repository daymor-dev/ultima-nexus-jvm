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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.readable;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterExistsById;
import dev.daymor.ultimanexus.jvm.application.port.input.readable.InputPortExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MvcControllerExistsById} default method delegation
 * to the input adapter.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcControllerExistsByIdTest {

    /** Test ID value. */
    private static final int TEST_ID = 42;

    @Nested
    class ExistsByIdTests {

        @Test
        void shouldDelegateToAdapterWhenExistsByIdCalled() {

            // Arrange
            final ResponseEntity<?> expected = ResponseEntity.ok(true);
            final StubController controller = new StubController(expected);

            // Act
            final ResponseEntity<?> result = controller.existsById(TEST_ID);

            // Assert
            assertThat(result).isSameAs(expected);
        }
    }

    /**
     * Stub controller for testing the default method.
     */
    private static final class StubController
        implements MvcControllerExistsById<Integer, Integer, TestIdentifiable<Integer>> {

        /** The response to return. */
        private final ResponseEntity<?> response;

        StubController(final ResponseEntity<?> response) {

            this.response = response;
        }

        @Override
        public InputAdapterExistsById<Integer, Integer, ResponseEntity<?>> getInputAdapterExistsById() {

            return new StubInputAdapterExistsById(response);
        }
    }

    /**
     * Stub adapter that returns a fixed response.
     */
    private static final class StubInputAdapterExistsById
        implements InputAdapterExistsById<Integer, Integer, ResponseEntity<?>> {

        /** The response to return. */
        private final ResponseEntity<?> response;

        StubInputAdapterExistsById(final ResponseEntity<?> response) {

            this.response = response;
        }

        @Override
        public InputPortExistsById<Integer> getInputPortExistsById() {

            return null;
        }

        @Override
        public Adaptable<Integer, Integer, ResponseEntity<?>> existsByIdInputAdapters() {

            return null;
        }

        @Override
        public Adaptable<Boolean, ResponseEntity<?>, ResponseEntity<?>> existsByIdOutputAdapters() {

            return null;
        }

        @Override
        public ResponseEntity<?> existsById(final Integer id) {

            return response;
        }
    }
}
