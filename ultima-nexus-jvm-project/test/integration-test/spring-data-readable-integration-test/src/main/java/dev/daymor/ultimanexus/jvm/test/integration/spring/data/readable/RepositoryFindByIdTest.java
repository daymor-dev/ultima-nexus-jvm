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

package dev.daymor.ultimanexus.jvm.test.integration.spring.data.readable;

import java.io.Serializable;
import java.util.Optional;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.readable.RepositoryFindById;
import dev.daymor.ultimanexus.jvm.test.integration.spring.data.RepositoryTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test interface for {@link RepositoryFindById}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest} and
 * {@code @Transactional} to verify that your repository correctly
 * finds entities by their identifier against a real JPA slice.
 * The {@code @Transactional} annotation ensures that each test
 * method runs inside a transaction that is rolled back after the
 * test completes.
 * </p>
 *
 * <p>
 * This interface can be composed with other repository test
 * interfaces (such as {@link RepositoryExistsByIdTest}) in a
 * single test class. Shared template methods like
 * {@link #createEntity()}, {@link #persistEntity(Identifiable)},
 * and {@link #getNonExistentId()} only need to be implemented
 * once.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
 * import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
 * import org.springframework.transaction.annotation.Transactional;
 *
 * @DataJpaTest
 * @Transactional
 * class CompanyRepositoryIT
 *     implements RepositoryFindByIdTest<UUID, CompanyEntity>, RepositoryExistsByIdTest<UUID, CompanyEntity> {
 *
 *     @Autowired
 *     private CompanyRepository repository;
 *
 *     @Autowired
 *     private TestEntityManager entityManager;
 *
 *     @Override
 *     public RepositoryFindById<UUID, CompanyEntity> getRepositoryFindById() {
 *
 *         return repository;
 *     }
 *
 *     @Override
 *     public RepositoryExistsById<UUID, CompanyEntity> getRepositoryExistsById() {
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
 *         return entityManager.persistFlushFind(entity);
 *     }
 *
 *     @Override
 *     public UUID getNonExistentId() {
 *
 *         return UUID.fromString("00000000-0000-0000-0000-000000000000");
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        RepositoryFindById
 * @since      0.9.0
 */
public interface RepositoryFindByIdTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryTestBase<I, E> {

    /**
     * Returns the repository under test.
     *
     * @return The {@link RepositoryFindById} implementation to test.
     */
    RepositoryFindById<I, E> getRepositoryFindById();

    @Test
    @DisplayName("Should return entity when ID exists")
    default void shouldReturnEntityWhenIdExists() {

        // Arrange
        final E persisted = persistEntity(createEntity());
        final I id = persisted.getId();
        assertThat(id).isNotNull();

        // Act
        final Optional<E> result = getRepositoryFindById().findById(id);

        // Assert
        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(id);
    }

    @Test
    @DisplayName("Should return empty when ID does not exist")
    default void shouldReturnEmptyWhenIdDoesNotExist() {

        // Arrange
        final I id = getNonExistentId();

        // Act
        final Optional<E> result = getRepositoryFindById().findById(id);

        // Assert
        assertThat(result).isEmpty();
    }
}
