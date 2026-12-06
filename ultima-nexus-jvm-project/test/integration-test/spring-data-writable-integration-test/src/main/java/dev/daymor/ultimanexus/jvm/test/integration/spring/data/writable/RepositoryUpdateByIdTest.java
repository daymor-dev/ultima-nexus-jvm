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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositorySave;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test interface for verifying that a
 * {@link RepositorySave} correctly applies updates to an existing
 * managed entity and honours JPA optimistic-locking semantics.
 *
 * <p>
 * Unlike {@link RepositorySaveTest} which exercises the insert
 * path, this interface targets the merge path: the entity is
 * loaded, mutated, and re-saved. When the entity carries a JPA
 * {@code @Version} field, two implementer hooks
 * ({@link #mutateEntity(Identifiable)} and
 * {@link #buildStaleEntity(Identifiable)}) drive the optimistic
 * locking assertions. Implementers that have NO {@code @Version}
 * column on their entity may return {@code null} from
 * {@link #buildStaleEntity(Identifiable)} to opt out of the
 * stale-write assertion (the relevant test will be skipped via a
 * runtime assumption).
 * </p>
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest} and {@code @Transactional}. The
 * {@code @Transactional} annotation is inherited from
 * {@link dev.daymor.ultimanexus.jvm.test.integration.spring.data.RepositoryTestBase}
 * and ensures each test method runs inside a transaction that is
 * rolled back after the test completes.
 * </p>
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
 * class CompanyRepositoryIT implements RepositoryUpdateByIdTest<UUID, CompanyEntity> {
 *
 *     @Autowired
 *     private CompanyRepository repository;
 *
 *     @PersistenceContext
 *     private EntityManager entityManager;
 *
 *     @Override
 *     public RepositorySave<UUID, CompanyEntity> getRepositorySave() {
 *
 *         return repository;
 *     }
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
 *     public CompanyEntity mutateEntity(final CompanyEntity managed) {
 *
 *         managed.setName("Renamed");
 *         return managed;
 *     }
 *
 *     @Override
 *     public CompanyEntity buildStaleEntity(final CompanyEntity managed) {
 *
 *         return CompanyEntity.builder().id(managed.getId()).name("Stale").version(0L).build();
 *     }
 *
 *     @Override
 *     public EntityManager getEntityManager() {
 *
 *         return entityManager;
 *     }
 *
 *     @Override
 *     public Class<CompanyEntity> getEntityClass() {
 *
 *         return CompanyEntity.class;
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type implementing {@link Identifiable}.
 * @author     Malcolm Rozé
 * @see        RepositorySave
 * @since      0.9.0
 */
public interface RepositoryUpdateByIdTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryWritableTestBase<I, E> {

    /**
     * Returns the repository under test.
     *
     * @return The {@link RepositorySave} implementation to test.
     */
    RepositorySave<I, E> getRepositorySave();

    /**
     * Applies an in-place mutation to the given managed entity and
     * returns it. The returned instance is then re-saved by the
     * test to exercise the merge path.
     *
     * @param  managed The managed entity loaded from the
     *                 persistence context.
     * @return         The mutated entity (typically the same
     *                 instance).
     */
    E mutateEntity(E managed);

    /**
     * Builds a stale copy of the given managed entity for the
     * optimistic-locking assertion. Implementers MUST return a
     * detached entity whose {@code @Version} field is older than
     * the persisted version. When the entity has no
     * {@code @Version} column, return {@code null} to skip the
     * stale-write assertion.
     *
     * @param  managed The managed entity that has already been
     *                 updated at least once.
     * @return         A detached stale copy, or {@code null} when
     *                 the entity has no version column.
     */
    E buildStaleEntity(E managed);

    @Test
    @DisplayName("Should persist mutations when re-saving managed" + " entity")
    default void shouldPersistMutationsWhenResavingManagedEntity() {

        // Arrange
        final E persisted = persistEntity(createEntity());
        final I id = persisted.getId();
        assertThat(id).isNotNull();
        getEntityManager().flush();
        getEntityManager().clear();

        // Act
        final E managed = getEntityManager().find(getEntityClass(), id);
        assertThat(managed).isNotNull();
        final E mutated = mutateEntity(managed);
        final E saved = getRepositorySave().save(mutated);
        getEntityManager().flush();

        // Assert
        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isEqualTo(id);
    }

    @Test
    @DisplayName("Should throw optimistic-locking exception on" + " stale write")
    default void shouldThrowOptimisticLockingExceptionOnStaleWrite() {

        // Arrange
        final E persisted = persistEntity(createEntity());
        final I id = persisted.getId();
        assertThat(id).isNotNull();

        final E managed = getEntityManager().find(getEntityClass(), id);
        assertThat(managed).isNotNull();
        mutateEntity(managed);
        getRepositorySave().save(managed);
        getEntityManager().flush();
        getEntityManager().clear();

        final E reloaded = getEntityManager().find(getEntityClass(), id);
        assertThat(reloaded).isNotNull();
        final E stale = buildStaleEntity(reloaded);

        if (stale == null) {

            return;
        }

        // Act / Assert
        assertThatThrownBy(() -> {

            getRepositorySave().save(stale);
            getEntityManager().flush();
        }).isInstanceOf(RuntimeException.class);
    }
}
