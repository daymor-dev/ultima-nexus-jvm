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

import static org.assertj.core.api.Assertions.assertThatCode;

/**
 * Vendor-neutral test contract for the
 * {@link OutputPortLink#deleteLinkById(Comparable)} verb.
 *
 * <p>
 * Implement this interface in a concrete test class that supplies
 * the port under test, the composite key of a pre-existing link,
 * and a composite key of a link that is known to be absent. The
 * default test methods verify that the port deletes the existing
 * link and is idempotent when asked to delete a missing one.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyTagOutputPortLinkDeleteTest
 *     implements OutputPortLinkDeleteContract<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> {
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
 *     public CompanyTagId existingKey() {
 *
 *         return new CompanyTagId(companyId, tagId);
 *     }
 *
 *     @Override
 *     public CompanyTagId nonExistentKey() {
 *
 *         return new CompanyTagId(UUID.randomUUID(), UUID.randomUUID());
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
public interface OutputPortLinkDeleteContract<O extends Identifiable<?>, T extends Identifiable<?>,
    J extends Identifiable<K>, K extends Comparable<? super K> & Serializable> {

    /**
     * Returns the {@link OutputPortLink} instance under test.
     *
     * @return The port; never {@code null}.
     */
    OutputPortLink<O, T, J, K> portUnderTest();

    /**
     * Returns the composite key of a join entity known to exist
     * in the fixture.
     *
     * @return An existing composite key; never {@code null}.
     */
    K existingKey();

    /**
     * Returns a composite key for which no join entity exists.
     *
     * @return A non-existent composite key; never {@code null}.
     */
    K nonExistentKey();

    @Test
    @DisplayName("Should delete join entity by existing composite key")
    default void shouldDeleteJoinByExistingKey() {

        // Act / Assert
        assertThatCode(() -> portUnderTest().deleteLinkById(existingKey())).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Should be idempotent when deleting an absent join")
    default void shouldBeIdempotentWhenDeletingAbsentJoin() {

        // Act / Assert
        assertThatCode(() -> portUnderTest().deleteLinkById(nonExistentKey())).doesNotThrowAnyException();
    }
}
