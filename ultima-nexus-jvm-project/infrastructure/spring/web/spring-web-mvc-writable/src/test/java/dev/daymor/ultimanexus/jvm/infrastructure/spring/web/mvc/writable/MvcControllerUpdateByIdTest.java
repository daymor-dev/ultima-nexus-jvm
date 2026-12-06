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
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.BiAdaptable;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterUpdateById;
import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MvcControllerUpdateById} default method delegation
 * to the input adapter.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcControllerUpdateByIdTest {

    /** Test ID value. */
    private static final int TEST_ID = 42;

    /** Test input value. */
    private static final String INPUT = "updated-entity";

    @Nested
    class UpdateByIdTests {

        @Test
        void shouldDelegateToAdapterWhenUpdateByIdCalled() {

            // Arrange
            final ResponseEntity<?> expected = ResponseEntity.ok("updated");
            final StubController controller = new StubController(expected);

            // Act
            final ResponseEntity<?> result = controller.updateById(TEST_ID, INPUT, null, null);

            // Assert
            assertThat(result).isSameAs(expected);
        }
    }

    /**
     * Stub controller for testing the default method.
     */
    private static final class StubController
        implements MvcControllerUpdateById<Integer, Integer, String, TestIdentifiable<Integer>> {

        /** The response to return. */
        private final ResponseEntity<?> response;

        StubController(final ResponseEntity<?> response) {

            this.response = response;
        }

        @Override
        public
            InputAdapterUpdateById<Integer, Integer, String, TestIdentifiable<Integer>, ResponseEntity<?>>
            getInputAdapterUpdateById() {

            return new StubInputAdapterUpdateById(response);
        }
    }

    /**
     * Stub adapter that returns a fixed response.
     */
    private static final class StubInputAdapterUpdateById
        implements InputAdapterUpdateById<Integer, Integer, String, TestIdentifiable<Integer>, ResponseEntity<?>> {

        /** The response to return. */
        private final ResponseEntity<?> response;

        StubInputAdapterUpdateById(final ResponseEntity<?> response) {

            this.response = response;
        }

        @Override
        public InputPortUpdateById<Integer, TestIdentifiable<Integer>> getInputPortUpdateById() {

            return null;
        }

        @Override
        public
            BiAdaptable<Integer, String, Integer, TestIdentifiable<Integer>, ResponseEntity<?>>
            updateByIdInputAdapters() {

            return null;
        }

        @Override
        public Adaptable<TestIdentifiable<Integer>, ResponseEntity<?>, ResponseEntity<?>> updateByIdOutputAdapters() {

            return null;
        }

        @Override
        public ResponseEntity<?> updateById(
            final Integer id, final String object, final Predicate<VersionSnapshot> precondition) {

            return response;
        }
    }
}
