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

import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortSave}
 * implementations.
 *
 * <p>
 * The contract verifies the save operation persists the supplied
 * model, returns it with a generated identifier, and that the
 * persisted state is visible through the read-back port. It is
 * intentionally backend-agnostic — no Spring container, no JPA,
 * no {@code @Transactional}.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortWritableTest implements OutputPortSaveContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     @Override
 *     public OutputPortSave<Company> portUnderTest() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     public Company newTransientModel() {
 *
 *         return Company.builder().name("Acme").build();
 *     }
 *
 *     @Override
 *     public OutputPortFindById<UUID, Company> readBackPort() {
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
 * @see        OutputPortSave
 * @since      0.9.0
 */
public interface OutputPortSaveContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends OutputPortWritableTestBase<I, M> {

    /**
     * Returns the {@link OutputPortSave} implementation under
     * test.
     *
     * @return The port instance.
     */
    OutputPortSave<M> portUnderTest();

    /**
     * Verifies the port persists the supplied transient model
     * and returns it with a non-null generated identifier.
     */
    @Test
    @DisplayName("Should persist model and assign generated id")
    default void shouldPersistModelAndAssignGeneratedId() {

        // Arrange
        final M model = newTransientModel();

        // Act
        final M saved = portUnderTest().save(model);

        // Assert
        assertThat(saved).isNotNull().extracting(Identifiable::getId).isNotNull();
    }

    /**
     * Verifies the persisted state is visible through the
     * read-back port after the save completes.
     */
    @Test
    @DisplayName("Should make saved model visible to read-back port")
    default void shouldMakeSavedModelVisibleToReadBackPort() {

        // Arrange
        final M model = newTransientModel();

        // Act
        final M saved = portUnderTest().save(model);

        // Assert
        assertThat(readBack(saved.getId())).isPresent();
    }
}
