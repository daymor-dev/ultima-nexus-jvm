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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable;

import java.io.Serializable;
import java.util.List;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data {@link Repository} fragment for listing the soft-deleted
 * entities of a restorable entity.
 *
 * <p>
 * Listing the deleted rows is the read counterpart of
 * {@link RepositoryRestoreById}. Because the framework's restorable
 * strategy applies {@code @SQLRestriction("deleted = false")}
 * unconditionally, a soft-deleted row is invisible to every derived query;
 * reading the trash therefore requires a native query that references the
 * {@code deleted} column directly. The generated repository overrides
 * {@link #findAllDeleted()} with the entity-specific native {@code @Query}
 * that bypasses the restriction — this fragment declares the contract the
 * output port depends on.
 * </p>
 *
 * {@snippet :
 * public interface DraftRepository extends RepositoryFindAllDeleted<UUID, DraftEntity> {
 *
 *     @Override
 *     @Query(value = "select * from draft where deleted = true", nativeQuery = true)
 *     List<DraftEntity> findAllDeleted();
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        RepositoryRestoreById
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryFindAllDeleted<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends Repository<E, I> {

    /**
     * Lists every soft-deleted entity. Implemented by the generated
     * repository as a native query that matches only soft-deleted rows,
     * since the always-on soft-delete restriction hides them from every
     * derived query.
     *
     * @return The soft-deleted entities; empty when none is deleted.
     */
    List<E> findAllDeleted();
}
