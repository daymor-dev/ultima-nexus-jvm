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

package dev.daymor.ultimanexus.jvm.adapter.output.writable;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OutputAdapterDeleteById}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OutputAdapterDeleteByIdTest {

    /** String ID used for input. */
    private static final String STRING_ID = "33";

    /** Parsed integer ID after adaptation. */
    private static final int ADAPTED_ID = 33;

    private static OutputAdapterDeleteById<String, Integer> createAdapter(final AtomicInteger deletedId) {

        return new OutputAdapterDeleteById<>() {

            @Override
            public Void deleteSourceById(final Integer id) {

                deletedId.set(id);
                return null;
            }

            @Override
            public Adaptable<String, Integer, Void> deleteByIdInputAdapters() {

                return Adaptable.from(Integer::parseInt);
            }

            @Override
            public Adaptable<Void, Void, Void> deleteByIdOutputAdapters() {

                return Adaptable.identity();
            }
        };
    }

    @Nested
    class DeleteByIdTests {

        @Test
        void shouldAdaptIdAndDelegateToSourceWhenCalled() {

            // Arrange
            final AtomicInteger deletedId = new AtomicInteger(-1);
            final OutputAdapterDeleteById<String, Integer> adapter = createAdapter(deletedId);

            // Act
            adapter.deleteById(STRING_ID);

            // Assert
            assertThat(deletedId.get()).isEqualTo(ADAPTED_ID);
        }
    }

    @Nested
    class DeleteSourceByIdTests {

        @Test
        void shouldDelegateToSourceDeletionWhenCalled() {

            // Arrange
            final AtomicInteger deletedId = new AtomicInteger(-1);
            final OutputAdapterDeleteById<String, Integer> adapter = createAdapter(deletedId);

            // Act
            final Void result = adapter.deleteSourceById(ADAPTED_ID);

            // Assert
            assertThat(result).isNull();
            assertThat(deletedId.get()).isEqualTo(ADAPTED_ID);
        }
    }
}
