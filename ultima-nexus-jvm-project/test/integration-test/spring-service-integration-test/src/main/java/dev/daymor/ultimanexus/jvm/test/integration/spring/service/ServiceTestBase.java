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

package dev.daymor.ultimanexus.jvm.test.integration.spring.service;

import java.io.Serializable;

import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Base interface defining shared template methods for service
 * integration tests.
 *
 * <p>
 * This interface centralizes the common methods
 * ({@link #createAndPersistEntity()} and
 * {@link #getNonExistentId()}) that are shared across multiple
 * service test interfaces. By declaring them in a single place,
 * Java can resolve the method signatures unambiguously when a
 * test class implements multiple service test interfaces.
 * </p>
 *
 * <p>
 * The {@link Transactional @Transactional} annotation ensures
 * that every default test method inherited from sub-interfaces
 * runs inside a transaction that is rolled back after the test
 * completes. This is required because Spring's test transaction
 * listener resolves {@code @Transactional} from the method's
 * declaring interface, not the concrete test class.
 * </p>
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
@Transactional
public interface ServiceTestBase<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>> {

    /**
     * Creates a new entity, persists it, and returns the managed
     * instance. Typically delegates to
     * {@code TestEntityManager.persistFlushFind}.
     *
     * @return A persisted entity with a generated ID.
     */
    E createAndPersistEntity();

    /**
     * Returns an ID that does not correspond to any persisted
     * entity.
     *
     * @return A non-existent ID.
     */
    I getNonExistentId();
}
