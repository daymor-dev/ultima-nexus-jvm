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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.naturalid;

import java.util.Map;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindByBusinessKey;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data repository fragment for looking up an entity by a
 * <em>compound</em> {@code @BusinessKey} (a multi-attribute natural id).
 *
 * <p>
 * The lookup key is an insertion-ordered map of natural-id attribute name
 * to its value (the generated controller assembles it from the typed path
 * segments, so Spring's conversion service has already coerced each value
 * to its declared type). To benefit from Hibernate's natural-id cache the
 * load must go through {@code Session.byNaturalId(...).using(...)}; a
 * repository interface's default method cannot reach the
 * {@code EntityManager}, so this fragment delegates to
 * {@link NaturalIdExecutorHolder}. The generated repository overrides
 * {@link #entityClass()} to return the {@code {Entity}Entity.class}
 * literal.
 * </p>
 *
 * {@snippet :
 * public interface TenantConfigRepository extends RepositoryFindByBusinessKeys<TenantConfigEntity> {
 *
 *     @Override
 *     default Class<TenantConfigEntity> entityClass() {
 *
 *         return TenantConfigEntity.class;
 *     }
 * }
 * }
 *
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        RepositoryFindByBusinessKey
 * @see        NaturalIdExecutorHolder
 * @since      0.9.0
 */
public interface RepositoryFindByBusinessKeys<E extends Identifiable<? extends Comparable<?>>>
    extends OutputPortFindByBusinessKey<Map<String, Object>, E> {

    /**
     * Returns the entity class the natural-id lookup targets. The
     * generated repository overrides this to return the
     * {@code {Entity}Entity.class} literal.
     *
     * @return the entity class.
     */
    Class<E> entityClass();

    @Override
    default Optional<E> findByBusinessKey(final Map<String, Object> businessKey) {

        return NaturalIdExecutorHolder.findByBusinessKeys(entityClass(), businessKey);
    }
}
