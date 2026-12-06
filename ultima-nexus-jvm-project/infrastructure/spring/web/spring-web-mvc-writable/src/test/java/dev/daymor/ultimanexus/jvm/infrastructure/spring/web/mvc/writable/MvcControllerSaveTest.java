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

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterSave;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MvcControllerSave} default method delegation to
 * the input adapter.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MvcControllerSaveTest {

    /** Test input value. */
    private static final String INPUT = "new-entity";

    @Nested
    class SaveTests {

        @Test
        void shouldDelegateToAdapterWhenSaveCalled() {

            // Arrange
            final ResponseEntity<?> expected = ResponseEntity.status(HttpStatus.CREATED).build();
            final StubController controller = new StubController(expected);

            // Act
            final ResponseEntity<?> result = controller.save(INPUT);

            // Assert
            assertThat(result).isSameAs(expected);
        }
    }

    /**
     * Stub controller for testing the default method.
     */
    private static final class StubController
        implements MvcControllerSave<Integer, Integer, String, TestIdentifiable<Integer>> {

        /** The response to return. */
        private final ResponseEntity<?> response;

        StubController(final ResponseEntity<?> response) {

            this.response = response;
        }

        @Override
        public
            InputAdapterSave<Integer, Integer, String, TestIdentifiable<Integer>, ResponseEntity<?>>
            getInputAdapterSave() {

            return new StubInputAdapterSave(response);
        }
    }

    /**
     * Stub adapter that returns a fixed response.
     */
    private static final class StubInputAdapterSave
        implements InputAdapterSave<Integer, Integer, String, TestIdentifiable<Integer>, ResponseEntity<?>> {

        /** The response to return. */
        private final ResponseEntity<?> response;

        StubInputAdapterSave(final ResponseEntity<?> response) {

            this.response = response;
        }

        @Override
        public InputPortSave<Integer, TestIdentifiable<Integer>> getInputPortSave() {

            return null;
        }

        @Override
        public Adaptable<String, TestIdentifiable<Integer>, ResponseEntity<?>> saveInputAdapters() {

            return null;
        }

        @Override
        public Adaptable<TestIdentifiable<Integer>, ResponseEntity<?>, ResponseEntity<?>> saveOutputAdapters() {

            return null;
        }

        @Override
        public ResponseEntity<?> save(final String object) {

            return response;
        }
    }
}
