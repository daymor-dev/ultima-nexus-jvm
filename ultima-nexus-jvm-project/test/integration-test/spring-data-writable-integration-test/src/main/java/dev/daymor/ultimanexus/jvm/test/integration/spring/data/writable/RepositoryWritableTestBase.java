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

package dev.daymor.ultimanexus.jvm.test.integration.spring.data.writable;

import java.io.Serializable;

import jakarta.persistence.EntityManager;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.test.integration.spring.data.RepositoryTestBase;

/**
 * Base interface defining shared template methods for writable
 * repository integration tests.
 *
 * <p>
 * This interface centralizes the common methods
 * ({@link #getEntityManager()} and {@link #getEntityClass()})
 * that are shared across writable repository test interfaces.
 * By declaring them in a single place, Java can resolve the
 * method signatures unambiguously when a test class implements
 * both {@link RepositorySaveTest} and
 * {@link RepositoryDeleteByIdTest}.
 * </p>
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface RepositoryWritableTestBase<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryTestBase<I, E> {

    /**
     * Returns the JPA {@link EntityManager} for flushing and
     * clearing the persistence context during tests.
     *
     * @return The entity manager.
     */
    EntityManager getEntityManager();

    /**
     * Returns the entity class for use with
     * {@link EntityManager#find(Class, Object)}.
     *
     * @return The entity class.
     */
    Class<E> getEntityClass();
}
