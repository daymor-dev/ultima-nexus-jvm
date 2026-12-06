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

import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable.ServiceDeleteById;
import dev.daymor.ultimanexus.jvm.test.integration.spring.service.ServiceTestBase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test interface for {@link ServiceDeleteById}
 * implementations.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest}, {@code @Transactional}, and
 * {@code @Import} (your service and output port classes) to
 * verify that your service correctly deletes entities through the
 * output port to the repository against a real JPA slice. The
 * {@code @Transactional} annotation is inherited from
 * {@link ServiceTestBase} and ensures that each test method runs
 * inside a transaction that is rolled back after the test
 * completes.
 * </p>
 *
 * <p>
 * This interface extends {@link ServiceTestBase} so the template
 * methods {@link #createAndPersistEntity()} and
 * {@link #getNonExistentId()} are shared across all service test
 * interfaces. When implementing this interface together with
 * {@link ServiceSaveTest} or {@link ServiceUpdateByIdTest}, those
 * methods only need to be supplied once.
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
 * class CompanyServiceIT implements ServiceDeleteByIdTest<UUID, CompanyEntity> {
 *
 *     @Autowired
 *     private CompanyService service;
 *
 *     @Autowired
 *     private TestEntityManager entityManager;
 *
 *     @Override
 *     public ServiceDeleteById<UUID, CompanyEntity> getServiceDeleteById() {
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
 * @param  <E> The entity type implementing {@link Identifiable}.
 * @author     Malcolm Rozé
 * @see        ServiceDeleteById
 * @since      0.9.0
 */
public interface ServiceDeleteByIdTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends ServiceTestBase<I, E> {

    /**
     * Returns the service under test.
     *
     * @return The {@link ServiceDeleteById} implementation to
     *         test.
     */
    ServiceDeleteById<I, E> getServiceDeleteById();

    @Test
    @DisplayName("Should delete entity when it exists")
    default void shouldDeleteWhenEntityExists() {

        // Arrange
        final E persisted = createAndPersistEntity();
        final I id = persisted.getId();
        assertThat(id).isNotNull();

        // Act / Assert
        assertThatCode(() -> getServiceDeleteById().deleteById(id)).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("Should throw NotFoundException when entity does" + " not exist")
    default void shouldThrowNotFoundWhenEntityDoesNotExist() {

        // Arrange
        final I id = getNonExistentId();

        // Act / Assert
        assertThatThrownBy(() -> getServiceDeleteById().deleteById(id)).isInstanceOf(NotFoundException.class);
    }
}
