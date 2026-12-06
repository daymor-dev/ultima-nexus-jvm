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

package dev.daymor.ultimanexus.jvm.test.application.port.output.readable;

import java.io.Serializable;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link OutputPortFindById}
 * implementations.
 *
 * <p>
 * The contract verifies the two observable outcomes of the read
 * port: a populated {@link Optional} when the identifier resolves
 * to a stored fixture, and an empty {@link Optional} when no
 * fixture carries that identifier. It is intentionally backend-
 * agnostic — no Spring container, no JPA, no
 * {@code @Transactional}. Compose with any persistence
 * implementation by supplying the template methods.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortReadableTest implements OutputPortFindByIdContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     private final Company seeded = adapter.seed(new Company("Acme"));
 *
 *     @Override
 *     public OutputPortFindById<UUID, Company> portUnderTest() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     public UUID existingId() {
 *
 *         return seeded.getId();
 *     }
 *
 *     @Override
 *     public UUID nonExistentId() {
 *
 *         return UUID.fromString("00000000-0000-0000-0000-000000000000");
 *     }
 *
 *     @Override
 *     public Company expectedModelForExistingId() {
 *
 *         return seeded;
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortFindById
 * @since      0.9.0
 */
public interface OutputPortFindByIdContract<I extends Comparable<? super I> & Serializable, M extends Identifiable<I>>
    extends OutputPortReadableTestBase<I, M> {

    /**
     * Returns the {@link OutputPortFindById} implementation under
     * test.
     *
     * @return The port instance.
     */
    OutputPortFindById<I, M> portUnderTest();

    /**
     * Returns the model the store should yield for
     * {@link #existingId()}. Compared with AssertJ
     * {@code isEqualTo}, so the implementation must honour the
     * model's {@code equals} contract.
     *
     * @return The expected model for the existing identifier.
     */
    M expectedModelForExistingId();

    /**
     * Verifies the port yields a populated {@link Optional}
     * carrying the expected model when the identifier resolves
     * to a persisted fixture.
     */
    @Test
    @DisplayName("Should return populated Optional when id exists")
    default void shouldReturnPopulatedOptionalWhenIdExists() {

        // Arrange
        final I id = existingId();

        // Act
        final Optional<M> result = portUnderTest().findById(id);

        // Assert
        assertThat(result).isPresent().get().isEqualTo(expectedModelForExistingId());
    }

    /**
     * Verifies the port yields an empty {@link Optional} when
     * the identifier does not match any persisted fixture.
     */
    @Test
    @DisplayName("Should return empty Optional when id does not exist")
    default void shouldReturnEmptyOptionalWhenIdDoesNotExist() {

        // Arrange
        final I id = nonExistentId();

        // Act
        final Optional<M> result = portUnderTest().findById(id);

        // Assert
        assertThat(result).isEmpty();
    }
}
