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
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceSave;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test interface for {@link ServiceSave}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest}, {@code @Transactional}, and
 * {@code @Import} (your service and output port classes) to
 * verify that your service correctly saves new entities through
 * the output port to the repository against a real JPA slice. The
 * {@code @Transactional} annotation ensures that each test method
 * runs inside a transaction that is rolled back after the test
 * completes.
 * </p>
 *
 * <p>
 * This interface can be composed with other service test
 * interfaces (such as {@code ServiceFindByIdTest} or
 * {@code ServiceDeleteByIdTest}) in a single test class.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 *
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
 * import org.springframework.context.annotation.Import;
 * import org.springframework.transaction.annotation.Transactional;
 *
 * @DataJpaTest
 * @Transactional
 * @Import({
 *     CompanyService.class, CompanyOutputPort.class
 * })
 * class CompanyServiceIT implements ServiceSaveTest<UUID, CompanyEntity> {
 *
 *     @Autowired
 *     private CompanyService service;
 *
 *     @Override
 *     public ServiceSave<UUID, CompanyEntity> getServiceSave() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public CompanyEntity createEntityWithoutId() {
 *
 *         return CompanyEntity.builder().name("Acme").build();
 *     }
 *
 *     @Override
 *     public CompanyEntity createEntityWithId(final UUID id) {
 *
 *         return CompanyEntity.builder().id(id).name("Acme").build();
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type.
 * @author     Malcolm Rozé
 * @see        ServiceSave
 * @since      0.9.0
 */
public interface ServiceSaveTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends ServiceWritableTestBase<I, E> {

    /**
     * Returns the service under test.
     *
     * @return The {@link ServiceSave} implementation to test.
     */
    ServiceSave<I, E> getServiceSave();

    /**
     * Creates a new entity with the given ID.
     *
     * @param  id The ID to assign.
     * @return    A new entity instance with the given ID.
     */
    E createEntityWithId(I id);

    @Test
    @DisplayName("Should save entity when ID is null")
    default void shouldSaveEntityWhenIdIsNull() {

        // Arrange
        final E entity = createEntityWithoutId();

        // Act
        final E saved = getServiceSave().save(entity);

        // Assert
        assertThat(saved).isNotNull();
        assertThat(saved.getId()).isNotNull();
    }

    @Test
    @DisplayName("Should throw InvalidInputException when ID is" + " not null")
    default void shouldThrowInvalidInputWhenIdIsNotNull() {

        // Arrange
        final E savedEntity = getServiceSave().save(createEntityWithoutId());
        final I id = savedEntity.getId();
        assertThat(id).isNotNull();
        final E entity = createEntityWithId(id);

        // Act / Assert
        assertThatThrownBy(() -> getServiceSave().save(entity)).isInstanceOf(InvalidInputException.class);
    }
}
