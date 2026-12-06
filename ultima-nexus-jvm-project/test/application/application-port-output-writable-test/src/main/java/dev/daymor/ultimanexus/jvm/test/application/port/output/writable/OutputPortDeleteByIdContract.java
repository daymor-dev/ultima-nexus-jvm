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

package dev.daymor.ultimanexus.jvm.test.application.port.output.writable;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Vendor-neutral test contract for {@link OutputPortDeleteById}
 * implementations.
 *
 * <p>
 * The contract verifies the delete operation removes the row
 * matched by the supplied identifier and that subsequent deletes
 * of the same identifier complete silently — output ports are
 * idempotent. The fixture must produce a hit before deletion and
 * a miss after.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortWritableTest implements OutputPortDeleteByIdContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     @Override
 *     public OutputPortDeleteById<UUID> portUnderTest() {
 *
 *         return adapter;
 *     }
 *
 *     // ... other base methods
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortDeleteById
 * @since      0.9.0
 */
public interface OutputPortDeleteByIdContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends OutputPortWritableTestBase<I, M> {

    /**
     * Returns the {@link OutputPortDeleteById} implementation
     * under test.
     *
     * @return The port instance.
     */
    OutputPortDeleteById<I> portUnderTest();

    /**
     * Verifies the port removes the persisted row matched by
     * the supplied identifier so the read-back port no longer
     * yields the model.
     */
    @Test
    @DisplayName("Should remove model when id exists")
    default void shouldRemoveModelWhenIdExists() {

        // Arrange
        final I id = existingId();

        // Act
        portUnderTest().deleteById(id);

        // Assert
        assertThat(readBack(id)).isEmpty();
    }

    /**
     * Verifies the port completes without throwing when the
     * supplied identifier matches no persisted row — output
     * ports are idempotent.
     */
    @Test
    @DisplayName("Should complete silently when id does not exist")
    default void shouldCompleteSilentlyWhenIdDoesNotExist() {

        // Arrange
        final I id = nonExistentId();

        // Act / Assert
        assertThatCode(() -> portUnderTest().deleteById(id)).doesNotThrowAnyException();
    }
}
