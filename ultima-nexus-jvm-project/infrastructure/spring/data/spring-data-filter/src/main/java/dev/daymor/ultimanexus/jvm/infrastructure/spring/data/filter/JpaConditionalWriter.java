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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.data.filter;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jpa.domain.Specification;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;

/**
 * Writes an entity over its stored row only while that row matches a
 * condition — the compare-and-set a generated JPA persistence adapter offers.
 *
 * <p>
 * The row is read with the condition in its {@code WHERE} clause under a
 * pessimistic write lock ({@code SELECT … FOR UPDATE}), and the lock is held
 * until the caller's transaction ends. A second caller racing for the same row
 * waits on that lock; once the first commits, the database evaluates the
 * second caller's condition against the row as the first left it, so it no
 * longer matches and the second caller gets nothing. Deciding in the locking
 * read, rather than reading the row and checking it in code, is what makes
 * two concurrent callers safe.
 * </p>
 *
 * <p>
 * The write itself goes through the persistence context — the matched row is
 * managed, the caller's {@code write} changes it, and the unit of work is
 * flushed — so cascades, lifecycle callbacks, auditing columns and converters
 * behave exactly as for any other update. A single {@code CriteriaUpdate} would
 * bypass all of them and cannot set collections or embeddables. For an entity
 * with a version the stored version must also equal the replacement's (when it
 * carries one), and the write advances the version exactly once — even when
 * the replacement changed nothing — so a replacement built from a stale read
 * never matches and every successful write is visible as a new version.
 * </p>
 *
 * <p>
 * The caller's transaction is required: without one the locking read fails
 * with the provider's transaction-required error rather than writing unlocked.
 * </p>
 *
 * {@snippet :
 *
 * Optional<TokenEntity> spent = JpaConditionalWriter.updateIf(entityManager, TokenEntity.class, id, unspent,
 *     replacement, locked -> entityManager.merge(replacement));
 * }
 *
 * @author Malcolm Rozé
 * @see    FilteredWritePredicateBuilder
 * @since  0.9.0
 */
public final class JpaConditionalWriter {

    /** The entity manager parameter's name, as a missing one is reported. */
    private static final String ENTITY_MANAGER = "entityManager";

    private JpaConditionalWriter() {

        // Not instantiable
    }

    /**
     * Writes over the row with the given identifier while it matches the
     * condition.
     *
     * {@snippet :
     *
     * Optional<JobEntity> claimed = JpaConditionalWriter.updateIf(entityManager, JobEntity.class, id, pending, running,
     *     locked -> entityManager.merge(running.toBuilder().version(locked.getVersion()).build()));
     * }
     *
     * @param  <E>           the entity type.
     * @param  entityManager the transaction-bound entity manager.
     * @param  entityClass   the entity class.
     * @param  id            the identifier of the row to write over.
     * @param  expected      what the stored row must still match; an empty
     *                       filter only requires the row to exist.
     * @param  replacement   the replacement as an entity; its version, when it
     *                       carries one, must equal the stored version.
     * @param  write         applies the replacement to the locked, managed row
     *                       and returns the managed entity it wrote.
     * @return               the written entity, or empty when no row matched.
     */
    public static <E> Optional<E> updateIf(
        final EntityManager entityManager, final Class<E> entityClass, final Object id, final FilterRequest expected,
        final E replacement, final UnaryOperator<E> write) {

        return updateIf(entityManager, entityClass, JpaLockingRead.byId(entityManager, entityClass, id), expected,
            replacement, write);
    }

    /**
     * Writes over the row a specification addresses while it matches the
     * condition.
     *
     * <p>
     * The peer an adapter calls for an entity whose rows belong to a subject:
     * {@code row} addresses the row by identifier within the caller's writable
     * scope, so a row the caller may not change is, like an absent one, a row
     * that does not match.
     * </p>
     *
     * {@snippet :
     *
     * Optional<NoteEntity> renamed = JpaConditionalWriter.updateIf(entityManager, NoteEntity.class,
     *     ownership.writableRow(id), unlocked, replacement, locked -> patched(locked, note));
     * }
     *
     * @param  <E>           the entity type.
     * @param  entityManager the transaction-bound entity manager.
     * @param  entityClass   the entity class.
     * @param  row           addresses the one row to write over.
     * @param  expected      what the stored row must still match.
     * @param  replacement   the replacement as an entity; its version, when it
     *                       carries one, must equal the stored version.
     * @param  write         applies the replacement to the locked, managed row
     *                       and returns the managed entity it wrote.
     * @return               the written entity, or empty when no row matched.
     */
    public static <E> Optional<E> updateIf(
        final EntityManager entityManager, final Class<E> entityClass, final Specification<E> row,
        final FilterRequest expected, final E replacement, final UnaryOperator<E> write) {

        Objects.requireNonNull(entityManager, ENTITY_MANAGER);
        Objects.requireNonNull(expected, "expected");
        Objects.requireNonNull(write, "write");
        final boolean versioned = JpaLockingRead.isVersioned(entityManager, entityClass);
        final @Nullable Object expectedVersion = versionOf(entityManager, replacement);

        return JpaLockingRead.lockMatching(entityManager, entityClass, row, expected, expectedVersion)
            .map(locked -> writeLocked(entityManager, locked, write, versioned));
    }

    /**
     * Writes only the named attributes of the replacement over the row with the given identifier while it
     * matches the condition.
     *
     * <p>
     * The row is read and locked exactly as for {@link #updateIf}, then only the named attributes are copied
     * from {@code replacement} onto the managed row and the unit of work is flushed: an attribute that is not
     * named is not part of the update, so a concurrent change to it survives, where a replacement would write
     * back the value the caller read. The identifier, the version, associations and collections cannot be
     * named. For an entity with a version the stored version must equal the replacement's (when it carries
     * one) and the write advances it exactly once.
     * </p>
     *
     * {@snippet :
     *
     * Optional<TokenEntity> revoked = JpaConditionalWriter.updateFieldsIf(entityManager, TokenEntity.class, id, live,
     *     replacement, Set.of("revokedAt"));
     * }
     *
     * @param  <E>           the entity type.
     * @param  entityManager the transaction-bound entity manager.
     * @param  entityClass   the entity class.
     * @param  id            the identifier of the row to write over.
     * @param  expected      what the stored row must still match; an empty filter only requires the row to
     *                       exist.
     * @param  replacement   carries the new values of the named attributes and, when versioned, the version
     *                       the caller read.
     * @param  fields        the names of the attributes to write; never empty.
     * @return               the written entity, or empty when no row matched.
     */
    public static <E> Optional<E> updateFieldsIf(
        final EntityManager entityManager, final Class<E> entityClass, final Object id, final FilterRequest expected,
        final E replacement, final Set<String> fields) {

        return updateFieldsIf(entityManager, entityClass, JpaLockingRead.byId(entityManager, entityClass, id), expected,
            replacement, fields);
    }

    /**
     * Writes only the named attributes over the row a specification addresses while it matches the condition.
     *
     * <p>
     * The peer an adapter calls for an entity whose rows belong to a subject: {@code row} addresses the row by
     * identifier within the caller's writable scope, so a row the caller may not change is, like an absent one,
     * a row that does not match.
     * </p>
     *
     * {@snippet :
     *
     * Optional<NoteEntity> renamed = JpaConditionalWriter.updateFieldsIf(entityManager, NoteEntity.class,
     *     ownership.writableRow(id), unlocked, replacement, Set.of("title"));
     * }
     *
     * @param  <E>           the entity type.
     * @param  entityManager the transaction-bound entity manager.
     * @param  entityClass   the entity class.
     * @param  row           addresses the one row to write over.
     * @param  expected      what the stored row must still match.
     * @param  replacement   carries the new values of the named attributes and, when versioned, the version
     *                       the caller read.
     * @param  fields        the names of the attributes to write; never empty.
     * @return               the written entity, or empty when no row matched.
     */
    public static <E> Optional<E> updateFieldsIf(
        final EntityManager entityManager, final Class<E> entityClass, final Specification<E> row,
        final FilterRequest expected, final E replacement, final Set<String> fields) {

        Objects.requireNonNull(entityManager, ENTITY_MANAGER);

        return updateIf(entityManager, entityClass, row, expected, replacement,
            JpaFieldCopy.onto(entityManager, entityClass, replacement, fields));
    }

    /**
     * Reads and locks the one row a specification selects, until the caller's transaction ends.
     *
     * <p>
     * The read an owned entity's by-id change or removal starts from: the database decides whether the row
     * lies within the caller's writable scope in the locking read ({@code SELECT … FOR UPDATE}), so a row
     * that changes owner in between is either locked first — and waits for this write — or no longer
     * matches. Reading the row unlocked and then writing it by id would leave that window open.
     * </p>
     *
     * {@snippet :
     *
     * NoteEntity managed = JpaConditionalWriter.lock(entityManager, NoteEntity.class, ownership.writableRow(id))
     *     .orElseThrow(() -> new NotFoundException(Note.class, id));
     * }
     *
     * @param  entityManager the entity manager of the caller's transaction.
     * @param  entityClass   the mapped entity class.
     * @param  row           the specification selecting the row.
     * @param  <E>           the entity type.
     * @return               the locked, managed row, or empty when none matches.
     */
    public static <
        E> Optional<E> lock(final EntityManager entityManager, final Class<E> entityClass, final Specification<E> row) {

        Objects.requireNonNull(entityManager, ENTITY_MANAGER);
        return JpaLockingRead.lockMatching(entityManager, entityClass, row, FilterRequest.empty(), null);
    }

    private static <E> E writeLocked(
        final EntityManager entityManager, final E locked, final UnaryOperator<E> write, final boolean versioned) {

        if (!versioned) {

            return flushed(entityManager, write.apply(locked));
        }
        final Object lockedVersion = versionOf(entityManager, locked);
        final E written = flushed(entityManager, write.apply(locked));

        // Dirty checking advances the version only when a column changed; a replacement equal to the stored
        // row is still a write the caller won, so it advances the version once, under the lock already held.
        if (Objects.equals(lockedVersion, versionOf(entityManager, written))) {

            entityManager.lock(written, LockModeType.PESSIMISTIC_FORCE_INCREMENT);
        }
        return written;
    }

    private static <E> E flushed(final EntityManager entityManager, final E written) {

        entityManager.flush();
        return written;
    }

    private static @Nullable Object versionOf(final EntityManager entityManager, final Object entity) {

        return entityManager.getEntityManagerFactory().getPersistenceUnitUtil().getVersion(entity);
    }
}
