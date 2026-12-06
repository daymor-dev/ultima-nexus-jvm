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

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortFindByBusinessKey;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data repository fragment for looking up an entity by its single
 * {@code @BusinessKey} (natural id).
 *
 * <p>
 * A derived {@code findBy<Key>} method would always hit the database; to
 * benefit from Hibernate's natural-id cache the lookup must go through
 * {@code Session.bySimpleNaturalId(...)}. A repository interface's default
 * method cannot reach the {@code EntityManager}, so this fragment
 * delegates to {@link NaturalIdExecutorHolder} — the static bridge the
 * framework auto-configuration wires with the singleton
 * {@code EntityManagerFactory}. The generated repository overrides
 * {@link #entityClass()} to return the {@code {Entity}Entity.class}
 * literal.
 * </p>
 *
 * {@snippet :
 * public interface PaymentRepository extends RepositoryFindByBusinessKey<String, PaymentEntity> {
 *
 *     @Override
 *     default Class<PaymentEntity> entityClass() {
 *
 *         return PaymentEntity.class;
 *     }
 * }
 * }
 *
 * @param  <K> The business-key value type (the natural-id field type).
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        NaturalIdExecutorHolder
 * @since      0.9.0
 */
public interface RepositoryFindByBusinessKey<K, E extends Identifiable<? extends Comparable<?>>>
    extends OutputPortFindByBusinessKey<K, E> {

    /**
     * Returns the entity class the natural-id lookup targets. The
     * generated repository overrides this to return the
     * {@code {Entity}Entity.class} literal.
     *
     * @return the entity class.
     */
    Class<E> entityClass();

    @Override
    default Optional<E> findByBusinessKey(final K businessKey) {

        return NaturalIdExecutorHolder.findByBusinessKey(entityClass(), businessKey);
    }
}
