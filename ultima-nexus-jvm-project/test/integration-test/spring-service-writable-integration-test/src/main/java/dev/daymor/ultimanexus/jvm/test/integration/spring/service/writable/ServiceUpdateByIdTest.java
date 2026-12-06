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

package dev.daymor.ultimanexus.jvm.test.integration.spring.service.writable;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceUpdateById;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test interface for {@link ServiceUpdateById}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest}, {@code @Transactional}, and
 * {@code @Import} (your service and output port classes) to
 * verify that your service correctly updates entities through the
 * output port to the repository against a real JPA slice. The
 * {@code @Transactional} annotation ensures that each test method
 * runs inside a transaction that is rolled back after the test
 * completes.
 * </p>
 *
 * <p>
 * This interface can be composed with other service test
 * interfaces in a single test class. Shared template methods like
 * {@link #createAndPersistEntity()},
 * {@link #createEntityWithoutId()}, and
 * {@link #getNonExistentId()} only need to be implemented once.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
 * import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
 * import org.springframework.context.annotation.Import;
 * import org.springframework.transaction.annotation.Transactional;
 *
 * @DataJpaTest
 * @Transactional
 * @Import({
 *     CompanyService.class, CompanyOutputPort.class
 * })
 * class CompanyServiceIT implements ServiceUpdateByIdTest<UUID, CompanyEntity> {
 *
 *     @Autowired
 *     private CompanyService service;
 *
 *     @Autowired
 *     private TestEntityManager entityManager;
 *
 *     @Override
 *     public ServiceUpdateById<UUID, CompanyEntity> getServiceUpdateById() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public CompanyEntity createAndPersistEntity() {
 *
 *         return entityManager.persistFlushFind(CompanyEntity.builder().name("Acme").build());
 *     }
 *
 *     @Override
 *     public CompanyEntity createModifiedEntity(final UUID id) {
 *
 *         return CompanyEntity.builder().id(id).name("Updated").build();
 *     }
 *
 *     @Override
 *     public CompanyEntity createEntityWithoutId() {
 *
 *         return CompanyEntity.builder().name("NoId").build();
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
 * @see        ServiceUpdateById
 * @since      0.9.0
 */
public interface ServiceUpdateByIdTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends ServiceWritableTestBase<I, E> {

    /**
     * Returns the service under test.
     *
     * @return The {@link ServiceUpdateById} implementation to
     *         test.
     */
    ServiceUpdateById<I, E> getServiceUpdateById();

    /**
     * Creates a modified entity with the given ID, suitable for
     * an update operation.
     *
     * @param  id The ID to assign.
     * @return    A new entity instance with modified data and the
     *            given ID.
     */
    E createModifiedEntity(I id);

    @Test
    @DisplayName("Should update entity when ID matches and entity" + " exists")
    default void shouldUpdateWhenIdMatchesAndEntityExists() {

        // Arrange
        final E persisted = createAndPersistEntity();
        final I id = persisted.getId();
        assertThat(id).isNotNull();
        final E modified = createModifiedEntity(id);

        // Act
        final E result = getServiceUpdateById().updateById(id, modified);

        // Assert
        assertThat(result).isNotNull();
        assertThat(result.getId()).isEqualTo(id);
    }

    @Test
    @DisplayName("Should update the addressed row when the model" + " has no ID")
    default void shouldUpdateAddressedRowWhenModelHasNoIdForUpdate() {

        // Arrange
        final E persisted = createAndPersistEntity();
        final I id = persisted.getId();
        assertThat(id).isNotNull();
        final E entityWithoutId = createEntityWithoutId();

        // Act
        final E result = getServiceUpdateById().updateById(id, entityWithoutId);

        // Assert
        assertThat(result.getId()).isEqualTo(id);
    }

    @Test
    @DisplayName("Should throw InvalidInputException when IDs" + " mismatch")
    default void shouldThrowInvalidInputWhenIdsMismatchForUpdate() {

        // Arrange
        final E persisted = createAndPersistEntity();
        final I id = persisted.getId();
        assertThat(id).isNotNull();
        final I differentId = getNonExistentId();
        final E modified = createModifiedEntity(differentId);

        // Act / Assert
        assertThatThrownBy(() -> getServiceUpdateById().updateById(id, modified))
            .isInstanceOf(InvalidInputException.class);
    }

    @Test
    @DisplayName("Should throw NotFoundException when entity does" + " not exist")
    default void shouldThrowNotFoundWhenEntityDoesNotExistForUpdate() {

        // Arrange
        final I id = getNonExistentId();
        final E modified = createModifiedEntity(id);

        // Act / Assert
        assertThatThrownBy(() -> getServiceUpdateById().updateById(id, modified)).isInstanceOf(NotFoundException.class);
    }
}
