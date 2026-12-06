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

import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortUpdateById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortUpdateById}
 * implementations.
 *
 * <p>
 * The contract verifies the update operation replaces the row
 * matched by the supplied identifier and returns the updated
 * model. Implementations must yield the same identifier on the
 * returned model. The fixture template is built by
 * {@link #replacementForExistingId(Comparable)} so the test can
 * supply a model that carries the correct id, and a model that
 * omits it must still write the addressed row: the identifier of
 * the call is authoritative.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortWritableTest implements OutputPortUpdateByIdContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     @Override
 *     public OutputPortUpdateById<UUID, Company> portUnderTest() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     public Company replacementForExistingId(final UUID id) {
 *
 *         return Company.builder().id(id).name("Updated").build();
 *     }
 *
 *     @Override
 *     public Company replacementWithoutId() {
 *
 *         return Company.builder().name("Updated").build();
 *     }
 *
 *     // ... other base methods
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortUpdateById
 * @since      0.9.0
 */
public interface OutputPortUpdateByIdContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends OutputPortWritableTestBase<I, M> {

    /**
     * Returns the {@link OutputPortUpdateById} implementation
     * under test.
     *
     * @return The port instance.
     */
    OutputPortUpdateById<I, M> portUnderTest();

    /**
     * Returns the replacement model the update will persist.
     * The model must carry the supplied identifier; the test
     * passes the result back into the port.
     *
     * @param  id The identifier the replacement model must
     *            carry.
     * @return    The replacement model.
     */
    M replacementForExistingId(I id);

    /**
     * Returns a replacement model that omits its own identifier,
     * as a request body that leaves the id to the address does.
     *
     * @return The replacement model, with a {@code null} id.
     */
    M replacementWithoutId();

    /**
     * Verifies the port replaces the existing row and returns
     * the updated model carrying the same identifier.
     */
    @Test
    @DisplayName("Should update model and return persisted state")
    default void shouldUpdateModelAndReturnPersistedState() {

        // Arrange
        final I id = existingId();
        final M replacement = replacementForExistingId(id);

        // Act
        final M updated = portUnderTest().updateById(id, replacement);

        // Assert
        assertThat(updated).isNotNull().extracting(Identifiable::getId).isEqualTo(id);
    }

    /**
     * Verifies the persisted state is visible through the
     * read-back port after the update completes.
     */
    @Test
    @DisplayName("Should make updated model visible to read-back port")
    default void shouldMakeUpdatedModelVisibleToReadBackPort() {

        // Arrange
        final I id = existingId();
        final M replacement = replacementForExistingId(id);

        // Act
        portUnderTest().updateById(id, replacement);

        // Assert
        assertThat(readBack(id)).isPresent();
    }

    /**
     * Verifies the addressed identifier is authoritative: a
     * replacement that omits its own id still writes the row the
     * identifier names and comes back carrying that identifier.
     */
    @Test
    @DisplayName("Should write the addressed row when the replacement omits its id")
    default void shouldWriteTheAddressedRowWhenTheReplacementOmitsItsId() {

        // Arrange
        final I id = existingId();

        // Act
        final M updated = portUnderTest().updateById(id, replacementWithoutId());

        // Assert
        assertThat(updated).isNotNull().extracting(Identifiable::getId).isEqualTo(id);
    }
}
