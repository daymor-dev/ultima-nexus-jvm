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
import java.util.function.Consumer;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.data.writable.RepositorySave;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test interface for verifying that partial updates
 * (patch semantics) applied to a managed JPA entity persist the
 * mutated fields while leaving the unspecified fields untouched.
 *
 * <p>
 * JPA repositories do not expose a dedicated {@code patchById}
 * method — partial updates are typically expressed by loading the
 * managed entity, mutating only the targeted fields via the
 * implementer-supplied {@link Consumer}, and relying on automatic
 * dirty-checking at transaction commit. This interface drives that
 * pattern and asserts that:
 * </p>
 * <ul>
 * <li>Mutations targeted by the patch are persisted.</li>
 * <li>Fields outside the patch retain their pre-patch values.</li>
 * </ul>
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest} and {@code @Transactional}.
 * The {@code @Transactional} annotation is inherited from
 * {@link dev.daymor.ultimanexus.jvm.test.integration.spring.data.RepositoryTestBase}.
 * </p>
 *
 * {@snippet :
 * import java.util.UUID;
 * import java.util.function.Consumer;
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
 * class CompanyRepositoryIT implements RepositoryPatchByIdTest<UUID, CompanyEntity> {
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
 *         return CompanyEntity.builder().name("Acme").city("Paris").build();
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
 *     public Consumer<CompanyEntity> partialMutation() {
 *
 *         return company -> company.setName("Patched");
 *     }
 *
 *     @Override
 *     public void assertPatchedFieldChanged(final CompanyEntity reloaded) {
 *
 *         assertThat(reloaded.getName()).isEqualTo("Patched");
 *     }
 *
 *     @Override
 *     public void assertUntouchedFieldUnchanged(final CompanyEntity reloaded) {
 *
 *         assertThat(reloaded.getCity()).isEqualTo("Paris");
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
public interface RepositoryPatchByIdTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryWritableTestBase<I, E> {

    /**
     * Returns the repository under test.
     *
     * @return The {@link RepositorySave} implementation to test.
     */
    RepositorySave<I, E> getRepositorySave();

    /**
     * Returns a consumer that applies the partial mutation to the
     * loaded managed entity. The consumer must mutate at least one
     * field — the test asserts the mutation is persisted via
     * {@link #assertPatchedFieldChanged(Identifiable)}.
     *
     * @return The partial-mutation consumer.
     */
    Consumer<E> partialMutation();

    /**
     * Asserts that the field(s) targeted by
     * {@link #partialMutation()} hold their post-patch values on the
     * reloaded entity.
     *
     * @param reloaded The entity loaded after the patch was applied
     *                 and the persistence context was cleared.
     */
    void assertPatchedFieldChanged(E reloaded);

    /**
     * Asserts that field(s) NOT targeted by
     * {@link #partialMutation()} retain their pre-patch values on
     * the reloaded entity.
     *
     * @param reloaded The entity loaded after the patch was applied
     *                 and the persistence context was cleared.
     */
    void assertUntouchedFieldUnchanged(E reloaded);

    @Test
    @DisplayName("Should persist targeted fields and leave others" + " unchanged")
    default void shouldPersistTargetedFieldsAndLeaveOthersUnchanged() {

        // Arrange
        final E persisted = persistEntity(createEntity());
        final I id = persisted.getId();
        assertThat(id).isNotNull();
        getEntityManager().flush();
        getEntityManager().clear();

        // Act
        final E managed = getEntityManager().find(getEntityClass(), id);
        assertThat(managed).isNotNull();
        partialMutation().accept(managed);
        getRepositorySave().save(managed);
        getEntityManager().flush();
        getEntityManager().clear();

        // Assert
        final E reloaded = getEntityManager().find(getEntityClass(), id);
        assertThat(reloaded).isNotNull();
        assertPatchedFieldChanged(reloaded);
        assertUntouchedFieldUnchanged(reloaded);
    }
}
