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

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.test.integration.spring.service.ServiceTestBase;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test interface for filtered bulk-write services
 * (filtered delete, filtered update, filtered patch) that
 * implement a {@code MAX_AFFECTED_ROWS} safety cap.
 *
 * <p>
 * Filtered writes are dangerous: a misconfigured filter can wipe
 * or mutate an entire table. The framework defends against this
 * with a per-call {@code maxAffectedRows} limit threaded through
 * {@code BulkLimits}. This interface exercises three observable
 * contracts:
 * </p>
 * <ul>
 * <li>A filtered write that matches strictly fewer rows than
 * the cap returns an affected-row count equal to the actual
 * matched count.</li>
 * <li>A filtered write whose matched count would exceed the cap
 * is rejected wholesale (all-or-nothing atomicity — no
 * partial application).</li>
 * <li>After a rejected over-limit write, the persistence state
 * remains untouched.</li>
 * </ul>
 *
 * <p>
 * The implementer supplies callbacks that
 * (a) build an arbitrary number of matching rows
 * ({@link #createAndPersistMatchingEntities(int)}),
 * (b) invoke the filtered write with a given safety limit
 * ({@link #executeFilteredWrite(long)}, returning the
 * affected-row count), and
 * (c) count the rows still matching the filter
 * ({@link #countMatching()}).
 * </p>
 *
 * {@snippet :
 * import java.util.List;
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
 * class CompanyServiceIT implements ServiceFilteredWriteTest<UUID, CompanyEntity> {
 *
 *     @Autowired
 *     private CompanyService service;
 *
 *     @Autowired
 *     private TestEntityManager entityManager;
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
 *
 *     @Override
 *     public void createAndPersistMatchingEntities(final int count) {
 *
 *         for (int i = 0; i < count; i++) {
 *
 *             entityManager.persistFlushFind(CompanyEntity.builder().name("Disposable").build());
 *         }
 *     }
 *
 *     @Override
 *     public long executeFilteredWrite(final long maxAffectedRows) {
 *
 *         return service.deleteAllFiltered(byName("Disposable"), BulkLimits.of(maxAffectedRows)).outcomes().size();
 *     }
 *
 *     @Override
 *     public long countMatching() {
 *
 *         return entityManager.getEntityManager()
 *             .createQuery("select count(c) from CompanyEntity c where c.name = 'Disposable'", Long.class)
 *             .getSingleResult();
 *     }
 * }
 * }
 *
 * @param  <I> The ID type (Comparable and Serializable).
 * @param  <E> The entity type implementing {@link Identifiable}.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ServiceFilteredWriteTest<I extends Comparable<? super I> & Serializable, E extends Identifiable<I>>
    extends ServiceTestBase<I, E> {

    /**
     * Number of matching rows seeded for the under-cap happy path.
     */
    int UNDER_CAP_ROW_COUNT = 3;

    /**
     * Safety cap supplied for the under-cap happy path. Chosen
     * comfortably above {@link #UNDER_CAP_ROW_COUNT}.
     */
    long UNDER_CAP_LIMIT = 10L;

    /**
     * Number of matching rows seeded for the over-cap rejection
     * test.
     */
    int OVER_CAP_ROW_COUNT = 5;

    /**
     * Safety cap supplied for the over-cap rejection test. Chosen
     * strictly below {@link #OVER_CAP_ROW_COUNT}.
     */
    long OVER_CAP_LIMIT = 2L;

    /**
     * Persists {@code count} entities that ALL match the filter
     * used by {@link #executeFilteredWrite(long)}.
     *
     * @param count The number of matching entities to persist.
     */
    void createAndPersistMatchingEntities(int count);

    /**
     * Invokes the filtered write under test with the given
     * per-call {@code maxAffectedRows} safety cap, and returns the
     * number of rows actually mutated. Implementers should pass the
     * cap into the service's {@code BulkLimits} parameter.
     *
     * @param  maxAffectedRows The per-call safety cap to apply.
     * @return                 The number of rows affected by the
     *                         write (zero when the matched count
     *                         exceeded the cap and the call was
     *                         rejected).
     */
    long executeFilteredWrite(long maxAffectedRows);

    /**
     * Returns the number of rows currently matching the filter.
     * Used to verify the persistence state after a rejected
     * over-limit write.
     *
     * @return The count of matching rows.
     */
    long countMatching();

    @Test
    @DisplayName("Should return matched count when under safety" + " cap")
    default void shouldReturnMatchedCountWhenUnderSafetyCap() {

        // Arrange
        createAndPersistMatchingEntities(UNDER_CAP_ROW_COUNT);

        // Act
        final long affected = executeFilteredWrite(UNDER_CAP_LIMIT);

        // Assert
        assertThat(affected).isEqualTo(UNDER_CAP_ROW_COUNT);
    }

    @Test
    @DisplayName("Should reject write and leave state untouched when" + " over safety cap")
    default void shouldRejectWriteAndLeaveStateUntouchedWhenOverSafetyCap() {

        // Arrange
        createAndPersistMatchingEntities(OVER_CAP_ROW_COUNT);
        final long beforeCount = countMatching();
        assertThat(beforeCount).isGreaterThanOrEqualTo(OVER_CAP_ROW_COUNT);

        // Act / Assert
        assertThatThrownBy(() -> executeFilteredWrite(OVER_CAP_LIMIT)).isInstanceOf(RuntimeException.class);
        assertThat(countMatching()).isEqualTo(beforeCount);
    }
}
