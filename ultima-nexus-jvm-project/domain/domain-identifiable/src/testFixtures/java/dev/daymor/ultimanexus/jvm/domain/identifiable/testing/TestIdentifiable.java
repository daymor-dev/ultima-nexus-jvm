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

package dev.daymor.ultimanexus.jvm.domain.identifiable.testing;

import java.io.Serializable;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Ready-to-use stub entity for unit testing code that depends on
 * {@link Identifiable}.
 *
 * <p>
 * {@code TestIdentifiable} eliminates the need to create a custom
 * {@link Identifiable} implementation in every test class. It
 * provides a nullable identifier and an optional name field,
 * covering the most common test scenarios: entities before
 * persistence (null ID), after persistence (non-null ID), and
 * entities with distinguishable data (name).
 * </p>
 *
 * {@snippet :
 *
 * // Entity before persistence (null ID)
 * var newEntity = new TestIdentifiable<Integer>(null, "Acme");
 *
 * // Entity after persistence (with ID)
 * var savedEntity = new TestIdentifiable<>(42, "Acme");
 *
 * // Entity with only an ID (no name needed)
 * var simpleEntity = new TestIdentifiable<>(1);
 * }
 *
 * @param  id   The identifier (may be {@code null}).
 * @param  name An optional name for distinguishing entities in
 *              assertions (may be {@code null}).
 * @param  <I>  The identifier type.
 * @author      Malcolm Rozé
 * @see         Identifiable
 * @since       0.9.0
 */
public record TestIdentifiable<I extends Comparable<? super I> & Serializable>(@Nullable I id, @Nullable String name)
    implements Identifiable<I> {

    /**
     * Creates a {@code TestIdentifiable} with only an identifier and
     * no name.
     *
     * {@snippet :
     * var entity = new TestIdentifiable<>(42);
     * assert entity.name() == null;
     * }
     *
     * @param id The identifier (may be {@code null}).
     */
    public TestIdentifiable(@Nullable final I id) {

        this(id, null);
    }

    @Override
    @Nullable
    public I getId() {

        return id;
    }
}
