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

package dev.daymor.ultimanexus.jvm.test.application.port.output.link;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.output.link.OutputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for the
 * {@link OutputPortLink#saveLink(Identifiable)} verb.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port under test and a fresh join entity to persist. The
 * default test methods verify that the port returns the persisted
 * join and that re-saving the same join is a no-op (upsert
 * semantics).
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyTagOutputPortLinkSaveTest
 *     implements OutputPortLinkSaveContract<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> {
 *
 *     private final OutputPortLink<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> port = ...;
 *
 *     @Override
 *     public OutputPortLink<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> portUnderTest() {
 *
 *         return port;
 *     }
 *
 *     @Override
 *     public CompanyTagEntity newJoinEntity() {
 *
 *         return CompanyTagEntity.builder().companyId(...).tagId(...).build();
 *     }
 * }
 * }
 *
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <J> The join entity type, identifiable by {@code K}.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @see        OutputPortLink
 * @since      0.9.0
 */
public interface OutputPortLinkSaveContract<O extends Identifiable<?>, T extends Identifiable<?>,
    J extends Identifiable<K>, K extends Comparable<? super K> & Serializable> {

    /**
     * Returns the {@link OutputPortLink} instance under test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortLink<O, T, J, K> portUnderTest();

    /**
     * Returns a fresh join entity that does not yet exist in the
     * underlying store.
     *
     * @return A new join entity; never {@code null}.
     */
    J newJoinEntity();

    @Test
    @DisplayName("Should persist join entity and return it")
    default void shouldPersistJoinEntityAndReturnIt() {

        // Arrange
        final J join = newJoinEntity();

        // Act
        final J saved = portUnderTest().saveLink(join);

        // Assert
        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(join.getId());
    }

    @Test
    @DisplayName("Should be idempotent when saving the same join twice")
    default void shouldBeIdempotentWhenSavingSameJoinTwice() {

        // Arrange
        final J join = newJoinEntity();
        portUnderTest().saveLink(join);

        // Act
        final J secondSave = portUnderTest().saveLink(join);

        // Assert
        assertThat(secondSave).isNotNull();
        assertThat(secondSave.getId()).isEqualTo(join.getId());
    }
}
