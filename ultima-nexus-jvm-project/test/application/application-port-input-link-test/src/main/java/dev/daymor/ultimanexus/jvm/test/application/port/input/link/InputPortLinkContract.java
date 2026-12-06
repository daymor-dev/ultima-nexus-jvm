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

package dev.daymor.ultimanexus.jvm.test.application.port.input.link;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.port.input.link.InputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vendor-neutral test contract for {@link InputPortLink}
 * implementations.
 *
 * <p>
 * Verifies that the port materialises and persists a join entity
 * between an owner and a target, derives a stable composite key
 * from the pair, and is idempotent under repeated invocations.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * class CompanyTagLinkTest implements InputPortLinkContract<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> {
 *
 *     @Override
 *     public InputPortLink<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> portUnderTest() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public CompanyEntity owner() {
 *
 *         return persistedAcme;
 *     }
 *
 *     @Override
 *     public TagEntity target() {
 *
 *         return persistedPriorityTag;
 *     }
 * }
 * }
 *
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <J> The join entity type, identifiable by {@code K}.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @see        InputPortLink
 * @since      0.9.0
 */
public interface InputPortLinkContract<O extends Identifiable<?>, T extends Identifiable<?>, J extends Identifiable<K>,
    K extends Comparable<? super K> & Serializable> {

    /**
     * Returns the {@link InputPortLink} instance under test.
     *
     * @return The port under test; never {@code null}.
     */
    InputPortLink<O, T, J, K> portUnderTest();

    /**
     * Returns the owner entity used in the link.
     *
     * @return The owner; never {@code null}.
     */
    O owner();

    /**
     * Returns the target entity used in the link.
     *
     * @return The target; never {@code null}.
     */
    T target();

    @Test
    @DisplayName("Should record a link between owner and target")
    default void shouldRecordLinkWhenInvoked() {

        // Arrange
        final InputPortLink<O, T, J, K> port = portUnderTest();
        final O owner = owner();
        final T target = target();
        final K key = port.toKey(owner, target);

        // Act
        port.link(owner, target);

        // Assert
        assertThat(port.existsLink(key)).isTrue();
    }

    @Test
    @DisplayName("Should be idempotent when invoked multiple times")
    default void shouldBeIdempotentWhenInvokedRepeatedly() {

        // Arrange
        final InputPortLink<O, T, J, K> port = portUnderTest();
        final O owner = owner();
        final T target = target();
        final K key = port.toKey(owner, target);

        // Act
        port.link(owner, target);
        port.link(owner, target);

        // Assert
        assertThat(port.existsLink(key)).isTrue();
    }
}
