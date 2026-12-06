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

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortLoadVersionSnapshot;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for
 * {@link OutputPortLoadVersionSnapshot} implementations.
 *
 * <p>
 * The contract verifies the freshness-coordinates lookup returns
 * a populated {@link Optional} when the identifier resolves to a
 * persisted fixture and an empty {@link Optional} otherwise. The
 * snapshot reads the resource's optimistic-lock version and
 * last-modified timestamp without hydrating the full model — both
 * components are nullable on the resulting {@link VersionSnapshot}
 * depending on whether the underlying entity has a
 * {@code @Version} column and a {@code @LastModifiedDate} column.
 * </p>
 *
 * {@snippet :
 * class CompanyOutputPortReadableTest implements OutputPortLoadVersionSnapshotContract<UUID, Company> {
 *
 *     private final InMemoryCompanyAdapter adapter = new InMemoryCompanyAdapter();
 *
 *     private final UUID seededId = adapter.seed(new Company("Acme")).getId();
 *
 *     @Override
 *     public OutputPortLoadVersionSnapshot<UUID> portUnderTest() {
 *
 *         return adapter;
 *     }
 *
 *     @Override
 *     public UUID existingId() {
 *
 *         return seededId;
 *     }
 *
 *     @Override
 *     public UUID nonExistentId() {
 *
 *         return UUID.fromString("00000000-0000-0000-0000-000000000000");
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortLoadVersionSnapshot
 * @see        VersionSnapshot
 * @since      0.9.0
 */
public interface OutputPortLoadVersionSnapshotContract<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> extends OutputPortReadableTestBase<I, M> {

    /**
     * Returns the {@link OutputPortLoadVersionSnapshot}
     * implementation under test.
     *
     * @return The port instance.
     */
    OutputPortLoadVersionSnapshot<I> portUnderTest();

    /**
     * Verifies the port yields a populated {@link Optional}
     * carrying the freshness-coordinates snapshot when the
     * identifier resolves to a persisted fixture.
     */
    @Test
    @DisplayName("Should return populated snapshot when id exists")
    default void shouldReturnPopulatedSnapshotWhenIdExists() {

        // Arrange
        final I id = existingId();

        // Act
        final Optional<VersionSnapshot> result = portUnderTest().loadVersionSnapshot(id);

        // Assert
        assertThat(result).isPresent();
    }

    /**
     * Verifies the port yields an empty {@link Optional} when
     * the identifier does not match any persisted fixture.
     */
    @Test
    @DisplayName("Should return empty snapshot when id does not exist")
    default void shouldReturnEmptySnapshotWhenIdDoesNotExist() {

        // Arrange
        final I id = nonExistentId();

        // Act
        final Optional<VersionSnapshot> result = portUnderTest().loadVersionSnapshot(id);

        // Assert
        assertThat(result).isEmpty();
    }
}
