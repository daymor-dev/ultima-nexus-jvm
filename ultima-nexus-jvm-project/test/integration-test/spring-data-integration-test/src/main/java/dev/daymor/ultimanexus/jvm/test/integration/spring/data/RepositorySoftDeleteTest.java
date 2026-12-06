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

package dev.daymor.ultimanexus.jvm.test.integration.spring.data;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test interface for verifying that an entity carrying
 * the Hibernate {@code @SoftDelete} annotation correctly soft-deletes
 * (sets a deletion marker) rather than physically removing the row.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest} and {@code @Transactional}. The
 * implementer supplies the soft-delete invocation
 * ({@link #softDeleteById(Comparable)}) plus two find variants
 * ({@link #findEntity(Comparable)} for the default-filtered query
 * and {@link #findEntityIncludingDeleted(Comparable)} for an
 * unfiltered query). The default tests then assert that:
 * </p>
 * <ul>
 * <li>After a soft-delete, {@link #findEntity(Comparable)}
 * returns {@code null} (default queries exclude soft-deleted
 * rows).</li>
 * <li>After a soft-delete,
 * {@link #findEntityIncludingDeleted(Comparable)} still
 * returns the row.</li>
 * <li>The soft-delete marker on the returned entity reports
 * {@code true} via
 * {@link #isSoftDeleted(Identifiable)}.</li>
 * </ul>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * import jakarta.persistence.EntityManager;
 * import jakarta.persistence.PersistenceContext;
 *
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
 * import org.springframework.transaction.annotation.Transactional;
 *
 * @DataJpaTest
 * @Transactional
 * class CompanyRepositoryIT implements RepositorySoftDeleteTest<UUID, CompanyEntity> {
 *
 *     @Autowired
 *     private CompanyRepository repository;
 *
 *     @PersistenceContext
 *     private EntityManager entityManager;
 *
 *     @Override
 *     public CompanyEntity createEntity() {
 *
 *         return CompanyEntity.builder().name("Acme").build();
 *     }
 *
 *     @Override
 *     public CompanyEntity persistEntity(final CompanyEntity entity) {
 *
 *         entityManager.persist(entity);
 *         entityManager.flush();
 *         return entity;
 *     }
 *
 *     @Override
 *     public UUID getNonExistentId() {
 *
 *         return UUID.fromString("00000000-0000-0000-0000-000000000000");
 *     }
 *
 *     @Override
 *     public void softDeleteById(final UUID id) {
 *
 *         repository.deleteById(id);
 *         entityManager.flush();
 *         entityManager.clear();
 *     }
 *
 *     @Override
 *     public CompanyEntity findEntity(final UUID id) {
 *
 *         return repository.findById(id).orElse(null);
 *     }
 *
 *     @Override
 *     public CompanyEntity findEntityIncludingDeleted(final UUID id) {
 *
 *         return entityManager.createQuery("select c from CompanyEntity c where c.id = :id", CompanyEntity.class)
 *             .setParameter("id", id)
 *             .getResultStream()
 *             .findFirst()
 *             .orElse(null);
 *     }
 *
 *     @Override
 *     public boolean isSoftDeleted(final CompanyEntity entity) {
 *
 *         return entity.isDeleted();
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type implementing {@link Identifiable}.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface RepositorySoftDeleteTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryTestBase<I, E> {

    /**
     * Invokes the repository's delete-by-id operation, which for a
     * {@code @SoftDelete}-annotated entity must translate to an
     * UPDATE that sets the deletion marker rather than a DELETE
     * that removes the row.
     *
     * @param id The ID of the entity to soft-delete.
     */
    void softDeleteById(I id);

    /**
     * Loads the entity via the default-filtered query path (which
     * MUST exclude soft-deleted rows).
     *
     * @param  id The entity ID.
     * @return    The entity, or {@code null} if not found (e.g.
     *            already soft-deleted).
     */
    E findEntity(I id);

    /**
     * Loads the entity via an unfiltered query path that includes
     * soft-deleted rows. Typically a native or hand-written JPQL
     * query that bypasses the default soft-delete filter.
     *
     * @param  id The entity ID.
     * @return    The entity, or {@code null} when truly absent.
     */
    E findEntityIncludingDeleted(I id);

    /**
     * Returns whether the given entity instance reports itself as
     * soft-deleted (i.e. the implementer's per-entity marker column
     * is set).
     *
     * @param  entity The entity to inspect.
     * @return        {@code true} when soft-deleted,
     *                {@code false} otherwise.
     */
    boolean isSoftDeleted(E entity);

    @Test
    @DisplayName("Should hide soft-deleted entity from default" + " query")
    default void shouldHideSoftDeletedEntityFromDefaultQuery() {

        // Arrange
        final E persisted = persistEntity(createEntity());
        final I id = persisted.getId();
        assertThat(id).isNotNull();

        // Act
        softDeleteById(id);

        // Assert
        assertThat(findEntity(id)).isNull();
    }

    @Test
    @DisplayName("Should still find soft-deleted entity via" + " unfiltered query")
    default void shouldStillFindSoftDeletedEntityViaUnfilteredQuery() {

        // Arrange
        final E persisted = persistEntity(createEntity());
        final I id = persisted.getId();
        assertThat(id).isNotNull();

        // Act
        softDeleteById(id);
        final E unfiltered = findEntityIncludingDeleted(id);

        // Assert
        assertThat(unfiltered).isNotNull();
        assertThat(isSoftDeleted(unfiltered)).isTrue();
    }
}
