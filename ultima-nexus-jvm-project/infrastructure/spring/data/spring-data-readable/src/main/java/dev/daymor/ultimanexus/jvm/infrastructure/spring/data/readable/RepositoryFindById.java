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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.readable;

import java.io.Serializable;
import java.util.Optional;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data {@link Repository} fragment for finding an entity by
 * its identifier.
 *
 * <p>
 * Extend this interface in your repository definition to expose a
 * single {@link #findById(Comparable)} method backed by Spring Data.
 * </p>
 *
 * {@snippet :
 * public interface CompanyRepository extends RepositoryFindById<Long, CompanyEntity> {}
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        Repository
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryFindById<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends Repository<E, I> {

    /**
     * Finds an entity by its ID.
     *
     * @param  id The ID of the entity to find.
     * @return    An {@link Optional} containing the entity if found, or empty
     *            if
     *            not found.
     */
    Optional<E> findById(I id);
}
