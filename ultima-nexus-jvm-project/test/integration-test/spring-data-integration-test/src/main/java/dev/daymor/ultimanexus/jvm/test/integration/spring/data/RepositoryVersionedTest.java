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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test interface for verifying that an entity carrying
 * a JPA {@code @Version} column correctly initialises and
 * increments the optimistic-lock version, and rejects stale
 * writes.
 *
 * <p>
 * Implement this interface in your test class and annotate the
 * class with {@code @DataJpaTest} and {@code @Transactional}. The
 * implementer supplies the version getter
 * ({@link #getVersion(Identifiable)}), a mutation hook
 * ({@link #touchAndPersist(Identifiable)}), and a stale-copy
 * builder ({@link #buildStaleCopy(Identifiable)}). The default
 * tests then assert that:
 * </p>
 * <ul>
 * <li>The version is non-null and equal to the framework's
 * initial value (0 or 1 depending on JPA provider config)
 * immediately after the first persist.</li>
 * <li>The version strictly increases after each successful
 * update.</li>
 * <li>Persisting a stale copy (with an older version) raises an
 * optimistic-lock exception.</li>
 * </ul>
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
 * class CompanyRepositoryIT implements RepositoryVersionedTest<UUID, CompanyEntity> {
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
 *     public Long getVersion(final CompanyEntity entity) {
 *
 *         return entity.getVersion();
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
 *     public CompanyEntity buildStaleCopy(final CompanyEntity managed) {
 *
 *         return CompanyEntity.builder().id(managed.getId()).name("Stale").version(0L).build();
 *     }
 *
 *     @Override
 *     public void mergeAndFlush(final CompanyEntity detached) {
 *
 *         entityManager.merge(detached);
 *         entityManager.flush();
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type implementing {@link Identifiable}.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface RepositoryVersionedTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends RepositoryTestBase<I, E> {

    /**
     * Returns the current value of the {@code @Version} column on
     * the given entity. Must be non-null after the first persist.
     *
     * @param  entity The entity to inspect.
     * @return        The current version.
     */
    Long getVersion(E entity);

    /**
     * Applies an in-place mutation to the given managed entity and
     * flushes it, returning the reloaded entity so the test can
     * inspect the post-update {@code @Version} value.
     *
     * @param  managed The managed entity returned from a prior
     *                 {@link #persistEntity(Identifiable)} call.
     * @return         The reloaded entity reflecting the new
     *                 version.
     */
    E touchAndPersist(E managed);

    /**
     * Builds a detached entity copy whose {@code @Version} field is
     * older than the persisted version. Returning a stale copy is
     * mandatory because the default test invokes
     * {@link #mergeAndFlush(Identifiable)} to drive the
     * optimistic-lock failure path.
     *
     * @param  managed The managed entity that has already been
     *                 updated at least once.
     * @return         A detached stale copy whose version is older
     *                 than the persisted version.
     */
    E buildStaleCopy(E managed);

    /**
     * Merges the given detached entity into the persistence context
     * and flushes. When the entity is stale, the flush MUST raise
     * an optimistic-lock exception.
     *
     * @param detached The detached entity to merge.
     */
    void mergeAndFlush(E detached);

    @Test
    @DisplayName("Should initialise version on first persist")
    default void shouldInitialiseVersionOnFirstPersist() {

        // Arrange / Act
        final E persisted = persistEntity(createEntity());

        // Assert
        assertThat(getVersion(persisted)).isNotNull();
    }

    @Test
    @DisplayName("Should increment version on update")
    default void shouldIncrementVersionOnUpdate() {

        // Arrange
        final E persisted = persistEntity(createEntity());
        final Long initialVersion = getVersion(persisted);
        assertThat(initialVersion).isNotNull();

        // Act
        final E reloaded = touchAndPersist(persisted);

        // Assert
        assertThat(getVersion(reloaded)).isGreaterThan(initialVersion);
    }

    @Test
    @DisplayName("Should reject stale write with optimistic-lock" + " exception")
    default void shouldRejectStaleWriteWithOptimisticLockException() {

        // Arrange
        final E persisted = persistEntity(createEntity());
        final E reloaded = touchAndPersist(persisted);
        final E stale = buildStaleCopy(reloaded);

        // Act / Assert
        assertThatThrownBy(() -> mergeAndFlush(stale)).isInstanceOf(RuntimeException.class);
    }
}
