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
import java.util.Optional;

import org.springframework.data.repository.NoRepositoryBean;
import org.springframework.data.repository.Repository;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring Data {@link Repository} fragment for restoring a soft-deleted
 * entity by its identifier.
 *
 * <p>
 * Restore is the inverse of delete on an entity that maps an explicit
 * soft-delete column (the strategy the framework emits for a
 * {@code restorable} entity: {@code @SQLDelete} +
 * {@code @SQLRestriction("deleted = false")}). Because
 * {@code @SQLRestriction} is always applied and cannot be toggled off, a
 * soft-deleted row is invisible to every derived query; both restoring it
 * and reading its freshness coordinates therefore require native queries
 * that reference the {@code deleted} column directly. The generated
 * repository overrides {@link #restoreById(Comparable)} and
 * {@link #findByIdIncludingDeleted(Comparable)} with the entity-specific
 * native {@code @Query} that bypasses the restriction — this fragment
 * declares the contract the output port depends on. The output port maps
 * the loaded entity to a version snapshot, keeping the readable contract
 * out of the data layer.
 * </p>
 *
 * {@snippet :
 * public interface DraftRepository extends RepositoryRestoreById<UUID, DraftEntity> {
 *
 *     @Override
 *     @Modifying
 *     @Query(value = "update draft set deleted = false where id = :id", nativeQuery = true)
 *     void restoreById(UUID id);
 *
 *     @Override
 *     @Query(value = "select * from draft where id = :id and deleted = true", nativeQuery = true)
 *     Optional<DraftEntity> findByIdIncludingDeleted(UUID id);
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        RepositoryDeleteById
 * @since      0.9.0
 */
@NoRepositoryBean
public interface RepositoryRestoreById<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends Repository<E, I> {

    /**
     * Restores a soft-deleted entity by clearing its {@code deleted}
     * marker. Implemented by the generated repository as a native
     * {@code @Modifying} update that bypasses the soft-delete
     * restriction.
     *
     * @param id The ID of the entity to restore.
     */
    void restoreById(I id);

    /**
     * Loads a soft-deleted entity by its ID so a conditional restore can
     * read its freshness coordinates ({@code @Version} / last-modified)
     * before restoring. Implemented by the generated repository as a
     * native query that matches only soft-deleted rows, since the
     * always-on soft-delete restriction hides them from every derived
     * query. The output port maps the returned entity to a version
     * snapshot.
     *
     * @param  id The ID of the soft-deleted entity.
     * @return    The soft-deleted entity when a row with the given ID
     *            exists and is deleted, or empty otherwise.
     */
    Optional<E> findByIdIncludingDeleted(I id);
}
