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

package dev.daymor.ultimanexus.jvm.test.integration.spring.service.readable;

import java.io.Serializable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.readable.ServiceExistsById;
import dev.daymor.ultimanexus.jvm.test.integration.spring.service.ServiceTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test interface for {@link ServiceExistsById}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest}, {@code @Transactional}, and
 * {@code @Import} (your service and output port classes) to
 * verify that your service correctly delegates exists-by-ID
 * operations through the output port to the repository against a
 * real JPA slice. The {@code @Transactional} annotation ensures
 * that each test method runs inside a transaction that is rolled
 * back after the test completes.
 * </p>
 *
 * <p>
 * This interface can be composed with other service test
 * interfaces (such as {@code ServiceFindByIdTest} or
 * {@code ServiceSaveTest}) in a single test class.
 * Shared template methods like
 * {@link #createAndPersistEntity()} and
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
 * class CompanyServiceIT implements ServiceExistsByIdTest<UUID, CompanyEntity> {
 *
 *     @Autowired
 *     private CompanyService service;
 *
 *     @Autowired
 *     private TestEntityManager entityManager;
 *
 *     @Override
 *     public ServiceExistsById<UUID> getServiceExistsById() {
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
 * @see        ServiceExistsById
 * @since      0.9.0
 */
public interface ServiceExistsByIdTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends ServiceTestBase<I, E> {

    /**
     * Returns the service under test.
     *
     * @return The {@link ServiceExistsById} implementation to test.
     */
    ServiceExistsById<I> getServiceExistsById();

    @Test
    @DisplayName("Should return true when entity exists")
    default void shouldReturnTrueWhenEntityExists() {

        // Arrange
        final E persisted = createAndPersistEntity();
        final I id = persisted.getId();
        assertThat(id).isNotNull();

        // Act
        final boolean result = getServiceExistsById().existsById(id);

        // Assert
        assertThat(result).isTrue();
    }

    @Test
    @DisplayName("Should return false when entity does not exist")
    default void shouldReturnFalseWhenEntityDoesNotExist() {

        // Arrange
        final I id = getNonExistentId();

        // Act
        final boolean result = getServiceExistsById().existsById(id);

        // Assert
        assertThat(result).isFalse();
    }
}
