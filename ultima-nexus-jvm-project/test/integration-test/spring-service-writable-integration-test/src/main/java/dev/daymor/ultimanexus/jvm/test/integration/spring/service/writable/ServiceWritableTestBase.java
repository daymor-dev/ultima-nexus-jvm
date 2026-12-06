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

package dev.daymor.ultimanexus.jvm.test.integration.spring.service.writable;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.test.integration.spring.service.ServiceTestBase;

/**
 * Base interface defining shared template methods for writable
 * service integration tests.
 *
 * <p>
 * This interface centralizes the common method
 * ({@link #createEntityWithoutId()}) that is shared across
 * writable service test interfaces. By declaring it in a single
 * place, Java can resolve the method signature unambiguously when
 * a test class implements both {@link ServiceSaveTest} and
 * {@link ServiceUpdateByIdTest}.
 * </p>
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ServiceWritableTestBase<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends ServiceTestBase<I, E> {

    /**
     * Creates a new entity without an ID. Used to test the
     * validation that rejects operations without an ID.
     *
     * @return A new entity instance with a {@code null} ID.
     */
    E createEntityWithoutId();
}
