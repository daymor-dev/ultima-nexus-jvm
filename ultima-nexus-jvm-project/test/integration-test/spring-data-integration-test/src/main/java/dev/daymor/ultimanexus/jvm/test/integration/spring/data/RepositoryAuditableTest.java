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
import java.time.Instant;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration test interface for verifying that an entity carrying
 * Spring Data auditing annotations (typically
 * {@code @CreatedDate}, {@code @LastModifiedDate}, and optionally
 * {@code @CreatedBy} / {@code @LastModifiedBy}) is populated by
 * the persistence layer on insert and update.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest},
 * {@code @EnableJpaAuditing}, and {@code @Transactional}. The
 * implementer supplies the persist/mutate hooks; the default tests
 * then assert that:
 * </p>
 * <ul>
 * <li>The {@code @CreatedDate} timestamp is non-null after the
 * initial insert.</li>
 * <li>The {@code @LastModifiedDate} timestamp moves forward (or
 * stays equal — clock skew tolerant) after a subsequent
 * update, while the {@code @CreatedDate} stays fixed.</li>
 * <li>When the implementer exposes a created-by principal via
 * {@link #getCreatedBy(Identifiable)} (returning non-null),
 * it matches the principal supplied via the
 * {@code AuditorAware} bean.</li>
 * </ul>
 *
 * {@snippet :
 * import java.time.Instant;
 * import java.util.UUID;
 *
 * import jakarta.persistence.EntityManager;
 * import jakarta.persistence.PersistenceContext;
 *
 * import org.springframework.beans.factory.annotation.Autowired;
 * import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
 * import org.springframework.data.jpa.repository.config.EnableJpaAuditing;
 * import org.springframework.transaction.annotation.Transactional;
 *
 * @DataJpaTest
 * @EnableJpaAuditing
 * @Transactional
 * class CompanyRepositoryIT implements RepositoryAuditableTest<UUID, CompanyEntity> {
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
 *     public CompanyEntity touchAndPersist(final CompanyEntity managed) {
 *
 *         managed.setName("Renamed");
 *         entityManager.flush();
 *         entityManager.clear();
 *         return entityManager.find(CompanyEntity.class, managed.getId());
 *     }
 *
 *     @Override
 *     public Instant getCreatedAt(final CompanyEntity entity) {
 *
 *         return entity.getCreatedAt();
 *     }
 *
 *     @Override
 *     public Instant getLastModifiedAt(final CompanyEntity entity) {
 *
 *         return entity.getLastModifiedAt();
 *     }
 *
 *     @Override
 *     public String getCreatedBy(final CompanyEntity entity) {
 *
 *         return entity.getCreatedBy();
 *     }
 *
 *     @Override
 *     public String getExpectedAuditorPrincipal() {
 *
 *         return "test-user";
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type implementing {@link Identifiable}.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface RepositoryAuditableTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryTestBase<I, E> {

    /**
     * Applies an in-place mutation to the given managed entity and
     * flushes it, returning the reloaded entity so the test can
     * inspect the post-update audit fields.
     *
     * @param  managed The managed entity returned from a prior
     *                 {@link #persistEntity(Identifiable)} call.
     * @return         The reloaded entity reflecting the update's
     *                 audit fields.
     */
    E touchAndPersist(E managed);

    /**
     * Returns the {@code @CreatedDate} timestamp of the given
     * entity. Must be non-null after an insert.
     *
     * @param  entity The entity to inspect.
     * @return        The created-at timestamp.
     */
    Instant getCreatedAt(E entity);

    /**
     * Returns the {@code @LastModifiedDate} timestamp of the given
     * entity. Must be non-null after an insert.
     *
     * @param  entity The entity to inspect.
     * @return        The last-modified-at timestamp.
     */
    Instant getLastModifiedAt(E entity);

    /**
     * Returns the {@code @CreatedBy} principal of the given entity,
     * or {@code null} when the implementer's entity does not track a
     * creating principal. When non-null, the test asserts the value
     * matches {@link #getExpectedAuditorPrincipal()}.
     *
     * @param  entity The entity to inspect.
     * @return        The principal that created the entity, or
     *                {@code null} when not tracked.
     */
    @Nullable
    String getCreatedBy(E entity);

    /**
     * Returns the principal value that the configured
     * {@code AuditorAware} bean supplies during the test. Only
     * used when {@link #getCreatedBy(Identifiable)} returns
     * non-null.
     *
     * @return The expected principal string.
     */
    String getExpectedAuditorPrincipal();

    @Test
    @DisplayName("Should populate audit timestamps on insert")
    default void shouldPopulateAuditTimestampsOnInsert() {

        // Arrange / Act
        final E persisted = persistEntity(createEntity());

        // Assert
        assertThat(getCreatedAt(persisted)).isNotNull();
        assertThat(getLastModifiedAt(persisted)).isNotNull();
    }

    @Test
    @DisplayName("Should preserve created-at and update modified-at" + " on update")
    default void shouldPreserveCreatedAtAndUpdateModifiedAtOnUpdate() {

        // Arrange
        final E persisted = persistEntity(createEntity());
        final Instant initialCreatedAt = getCreatedAt(persisted);
        final Instant initialModifiedAt = getLastModifiedAt(persisted);

        // Act
        final E reloaded = touchAndPersist(persisted);

        // Assert
        assertThat(getCreatedAt(reloaded)).isEqualTo(initialCreatedAt);
        assertThat(getLastModifiedAt(reloaded)).isAfterOrEqualTo(initialModifiedAt);
    }

    @Test
    @DisplayName("Should populate created-by principal when entity" + " tracks it")
    default void shouldPopulateCreatedByPrincipalWhenEntityTracksIt() {

        // Arrange
        final E persisted = persistEntity(createEntity());

        // Act
        final String createdBy = getCreatedBy(persisted);

        // Assert
        if (createdBy != null) {

            assertThat(createdBy).isEqualTo(getExpectedAuditorPrincipal());
        }
    }
}
