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
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositoryDeleteById;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test interface for {@link RepositoryDeleteById}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest} and
 * {@code @Transactional} to verify that your repository correctly
 * deletes entities by identifier against a real JPA slice. The
 * {@code @Transactional} annotation ensures that each test method
 * runs inside a transaction that is rolled back after the test
 * completes.
 * </p>
 *
 * <p>
 * This interface can be composed with other repository test
 * interfaces (such as {@code RepositorySaveTest}) in a single
 * test class. Shared template methods like
 * {@link #createEntity()}, {@link #persistEntity(Identifiable)},
 * {@link #getEntityManager()}, and {@link #getEntityClass()}
 * only need to be implemented once.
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
 * class CompanyRepositoryIT implements RepositoryDeleteByIdTest<UUID, CompanyEntity> {
 *
 *     @Autowired
 *     private CompanyRepository repository;
 *
 *     @PersistenceContext
 *     private EntityManager entityManager;
 *
 *     @Override
 *     public RepositoryDeleteById<UUID, CompanyEntity> getRepositoryDeleteById() {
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
 * @see        RepositoryDeleteById
 * @since      0.9.0
 */
public interface RepositoryDeleteByIdTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryWritableTestBase<I, E> {

    /**
     * Returns the repository under test.
     *
     * @return The {@link RepositoryDeleteById} implementation to
     *         test.
     */
    RepositoryDeleteById<I, E> getRepositoryDeleteById();

    @Test
    @DisplayName("Should delete entity when it exists")
    default void shouldDeleteEntityWhenExists() {

        // Arrange
        final E persisted = persistEntity(createEntity());
        final I id = persisted.getId();
        assertThat(id).isNotNull();

        // Act
        getRepositoryDeleteById().deleteById(id);
        getEntityManager().flush();
        getEntityManager().clear();

        // Assert
        final E found = getEntityManager().find(getEntityClass(), id);
        assertThat(found).isNull();
    }
}
