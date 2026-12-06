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

/**
 * Integration test interface for {@link RepositorySave}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest} and
 * {@code @Transactional} to verify that your repository correctly
 * persists entities against a real JPA slice. The
 * {@code @Transactional} annotation ensures that each test method
 * runs inside a transaction that is rolled back after the test
 * completes.
 * </p>
 *
 * <p>
 * This interface can be composed with other repository test
 * interfaces (such as
 * {@code RepositoryFindByIdTest} or
 * {@code RepositoryDeleteByIdTest}) in a single test class.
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
 * class CompanyRepositoryIT implements RepositorySaveTest<UUID, CompanyEntity> {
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
 *     public CompanyEntity createEntityWithoutId() {
 *
 *         return CompanyEntity.builder().name("Acme").build();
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
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        RepositorySave
 * @since      0.9.0
 */
public interface RepositorySaveTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryWritableTestBase<I, E> {

    /**
     * Returns the repository under test.
     *
     * @return The {@link RepositorySave} implementation to test.
     */
    RepositorySave<I, E> getRepositorySave();

    /**
     * Creates a new entity instance without an ID.
     * The ID should be {@code null} so that the persistence layer
     * generates one upon save.
     *
     * @return A new entity instance without an ID.
     */
    E createEntityWithoutId();

    @Test
    @DisplayName("Should persist entity with generated ID")
    default void shouldPersistEntityWithGeneratedId() {

        // Arrange
        final E entity = createEntityWithoutId();
        assertThat(entity.getId()).isNull();

        // Act
        final E saved = getRepositorySave().save(entity);

        // Assert
        assertThat(saved.getId()).isNotNull();

        getEntityManager().flush();
        getEntityManager().clear();

        final E found = getEntityManager().find(getEntityClass(), saved.getId());
        assertThat(found).isNotNull();
        assertThat(found.getId()).isEqualTo(saved.getId());
    }

    @Test
    @DisplayName("Should update entity when saving existing")
    default void shouldUpdateEntityWhenSavingExisting() {

        // Arrange
        final E entity = createEntityWithoutId();
        final E saved = getRepositorySave().save(entity);
        getEntityManager().flush();
        getEntityManager().clear();

        final I id = saved.getId();
        assertThat(id).isNotNull();

        // Act
        final E reloaded = getEntityManager().find(getEntityClass(), id);
        assertThat(reloaded).isNotNull();
        final E updated = getRepositorySave().save(reloaded);
        getEntityManager().flush();

        // Assert
        assertThat(updated.getId()).isEqualTo(id);
    }
}
