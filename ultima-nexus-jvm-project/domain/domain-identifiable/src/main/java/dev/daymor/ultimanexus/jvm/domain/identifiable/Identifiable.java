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

package dev.daymor.ultimanexus.jvm.domain.identifiable;

import java.io.Serializable;
import java.util.Comparator;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * Foundational interface for domain models that require unique
 * identification.
 *
 * <p>
 * {@code Identifiable} defines the identity contract at the core of the
 * Ultima Nexus hexagonal architecture. Every persistent domain entity
 * should implement this interface with an appropriate identifier type
 * that is both {@link Comparable} (to enable natural ordering) and
 * {@link java.io.Serializable} (to allow cross-boundary transfer).
 * </p>
 *
 * <p>
 * Because this interface extends {@link java.io.Serializable},
 * implementing classes are serializable by default. It also extends
 * {@link Comparable Comparable&lt;Identifiable&lt;I&gt;&gt;}, allowing
 * instances to be sorted and compared based on their identifier.
 * </p>
 *
 * <p>
 * The identifier may be {@code null} before an entity is persisted
 * (for example, when a new entity has not yet been assigned an
 * identifier by the persistence layer).
 * </p>
 *
 * <p>
 * Both identity accessors are supplied as defaults defined in terms of
 * each other, so a {@code record} with an {@code id} component implements
 * the contract by existing, and a class overrides {@link #getId()} as
 * before. {@link #compareTo(Identifiable)} is likewise a default, ordering
 * by identifier with unsaved instances (a {@code null} identifier) sorting
 * first — override it only when a type genuinely orders by something other
 * than its identity.
 * </p>
 *
 * {@snippet :
 * public record Company(@Nullable UUID id, String name) implements Identifiable<UUID> {
 *
 *     // Nothing else: the record's own `id()` accessor is the implementation.
 * }
 * }
 *
 * @param  <I> The type of the identifier. Must implement both
 *             {@link Comparable} (for natural ordering) and
 *             {@link java.io.Serializable} (for serialization).
 *             Common choices include {@link java.util.UUID},
 *             {@link Long}, and {@link String}.
 * @author     Malcolm Rozé
 * @see        java.io.Serializable
 * @see        java.lang.Comparable
 * @since      0.9.0
 */
public interface Identifiable<I extends Comparable<? super I> & Serializable>
    extends Serializable, Comparable<Identifiable<I>> {

    /**
     * Returns the unique identifier of this entity.
     *
     * <p>
     * The returned value may be {@code null} if this entity has not yet
     * been persisted or if no identifier has been assigned.
     * </p>
     *
     * {@snippet :
     * Identifiable<UUID> entity = getEntity();
     * UUID id = entity.getId();
     *
     * if (id != null) {
     *
     *     System.out.println("Entity ID: " + id);
     * }
     * }
     *
     * @return The unique identifier, or {@code null} if no identifier
     *         has been assigned yet.
     */
    @Nullable
    default I getId() {

        return id();
    }

    /**
     * Returns the unique identifier of this entity.
     *
     * <p>
     * This is the accessor a {@code record} already generates for a
     * component named {@code id}, so a record implementing this interface
     * satisfies the identity contract by declaring that component and
     * writing no method at all.
     * </p>
     *
     * <p>
     * A class instead overrides {@link #getId()}, which is the older name
     * and reads naturally on a bean. The two are defined in terms of each
     * other, so overriding either one is enough — but overriding
     * <strong>neither</strong> leaves them calling each other. That is a
     * mistake the compiler cannot catch, so the annotation processor
     * rejects it when it sees an annotated type that supplies no
     * identifier at all.
     * </p>
     *
     * {@snippet :
     * public record Company(@Nullable UUID id, String name) implements Identifiable<UUID> {
     *     // no identity method needed — the component accessor is the implementation
     * }
     * }
     *
     * @return The unique identifier, or {@code null} if no identifier
     *         has been assigned yet.
     */
    @Nullable
    default I id() {

        return getId();
    }

    /**
     * Compares this entity to another by identifier.
     *
     * <p>
     * Ordering follows the identifier's own natural order. An entity that
     * has not been persisted yet carries a {@code null} identifier and
     * sorts before every persisted one, so a mixed collection orders
     * without throwing.
     * </p>
     *
     * <p>
     * This default exists so an implementation only has to define
     * {@link #getId()}. Override it when a type orders by something other
     * than its identity — a generated entity does exactly that, to compare
     * in a way that tolerates a lazy persistence proxy.
     * </p>
     *
     * {@snippet :
     * List<Company> companies = new ArrayList<>(findAll());
     * Collections.sort(companies);
     * }
     *
     * @param  other The entity to compare against.
     * @return       A negative integer, zero, or a positive integer as this
     *               entity's identifier is less than, equal to, or greater
     *               than the other's.
     */
    @Override
    default int compareTo(final Identifiable<I> other) {

        return Objects.compare(getId(), other.getId(), Comparator.nullsFirst(Comparator.naturalOrder()));
    }
}
