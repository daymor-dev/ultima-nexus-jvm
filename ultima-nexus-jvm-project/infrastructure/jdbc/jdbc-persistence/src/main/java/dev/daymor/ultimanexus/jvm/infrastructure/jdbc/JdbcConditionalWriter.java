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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.mapping.PersistentPropertyAccessor;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalFieldSelection;

/**
 * Writes an entity over its stored row only while that row matches a
 * condition — the compare-and-set a generated Spring Data JDBC output adapter
 * offers.
 *
 * <p>
 * The row is first locked with the condition in the locking read's
 * {@code WHERE} clause ({@code SELECT … FOR UPDATE}); the lock is held until
 * the caller's transaction ends. A second caller racing for the same row waits
 * on that lock, and once the first commits the database evaluates the second
 * caller's condition against the row as the first left it, so it no longer
 * matches and the second caller writes nothing. Deciding in the locking read,
 * rather than reading the row and checking it in code, is what makes two
 * concurrent callers safe.
 * </p>
 *
 * <p>
 * The matched row is then written through
 * {@link JdbcAggregateOperations#update(Object)}, so every value goes through
 * the mapping's own conversions, entity callbacks and auditing run, and an
 * entity with a version property is written under Spring Data's optimistic
 * locking: its stored version must equal the entity's — the locking read
 * already required it — and the written entity carries the next version.
 * An entity that carries no version (a replacement built from a model that
 * does not hold one) is written over the version the locked row holds, which
 * {@link #withStoredVersion(Object)} supplies: without it Spring Data JDBC
 * would update without a version check and give two writes the same next
 * version. Spring Data JDBC offers no criteria-based update, and a
 * hand-written {@code UPDATE … SET} would bypass that mapping.
 * </p>
 *
 * <p>
 * The locking read is composed the way the backend's other hand-written
 * statements are: table and column names come from the mapping metadata and
 * every value is a bound parameter. It must run inside the caller's
 * transaction, which holds the lock until the write commits.
 * </p>
 *
 * {@snippet :
 *
 * JdbcConditionalWriter<TokenEntity> writer = new JdbcConditionalWriter<>(template, jdbc, TokenEntity.class);
 *
 * Optional<TokenEntity> spent = writer.updateIf(token.toBuilder().consumedAt(now).build(), unspent);
 * }
 *
 * @param  <E> the mapped entity type.
 * @author     Malcolm Rozé
 * @see        JdbcOwnedRows
 * @since      0.9.0
 */
public final class JdbcConditionalWriter<E> {

    /** The blocking Spring Data JDBC entry point the matched row is written through. */
    private final JdbcAggregateOperations operations;

    /** The named-parameter operations the locking read runs through. */
    private final NamedParameterJdbcOperations jdbc;

    /** The mapped entity type. */
    private final Class<E> entityType;

    /** Whether a row a soft delete hid is left unmatched. */
    private final boolean visibleOnly;

    /** The tenancy confining a tenant-scoped entity's writes to the current tenant's rows. */
    private final JdbcTenancy tenancy;

    /**
     * Creates a writer for one mapped entity type.
     *
     * @param aggregateOperations the blocking Spring Data JDBC entry point.
     * @param jdbcOperations      the named-parameter operations.
     * @param entityClass         the mapped entity type.
     */
    public JdbcConditionalWriter(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Class<E> entityClass) {

        this(aggregateOperations, jdbcOperations, entityClass, false, JdbcTenancy.none());
    }

    private JdbcConditionalWriter(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Class<E> entityClass, final boolean confinedToVisible, final JdbcTenancy confinement) {

        this.tenancy = Objects.requireNonNull(confinement, "confinement");
        this.operations = confinement.confine(Objects.requireNonNull(aggregateOperations, "aggregateOperations"));
        this.jdbc = Objects.requireNonNull(jdbcOperations, "jdbcOperations");
        this.entityType = Objects.requireNonNull(entityClass, "entityClass");
        this.visibleOnly = confinedToVisible;
    }

    /**
     * Creates a writer for a soft-deleting entity type that never matches a soft-deleted row.
     *
     * <p>
     * The visibility predicate joins the locking read's condition, so a row hidden since the entity was read is
     * simply one that does not match: the write affects nothing and returns empty, exactly as for an absent id,
     * and cannot reach into the trash.
     * </p>
     *
     * {@snippet :
     *
     * JdbcConditionalWriter<NoteEntity> writer = JdbcConditionalWriter.confinedToVisible(ops, jdbc, NoteEntity.class);
     * }
     *
     * @param  <T>                 the mapped entity type.
     * @param  aggregateOperations the blocking Spring Data JDBC entry point.
     * @param  jdbcOperations      the named-parameter operations.
     * @param  entityClass         the mapped entity type, which declares the soft-delete flag.
     * @return                     the writer.
     */
    public static <T> JdbcConditionalWriter<T> confinedToVisible(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Class<T> entityClass) {

        return new JdbcConditionalWriter<>(aggregateOperations, jdbcOperations, entityClass, true, JdbcTenancy.none());
    }

    /**
     * Returns this writer confining a tenant-scoped entity's writes to the current tenant's rows.
     *
     * <p>
     * The row lock every write takes first carries the tenant predicate, and the write itself runs through
     * confined aggregate operations, so a row of another tenant is answered exactly as an absent one. Without it
     * the writer refuses a tenant-scoped entity rather than write a row of any tenant.
     * </p>
     *
     * {@snippet :
     *
     * JdbcConditionalWriter<NoteEntity> writer
     *     = new JdbcConditionalWriter<>(template, jdbc, NoteEntity.class).confinedTo(tenancy);
     * }
     *
     * @param  confinement the tenancy of the entity.
     * @return             the confined writer.
     */
    public JdbcConditionalWriter<E> confinedTo(final JdbcTenancy confinement) {

        return new JdbcConditionalWriter<>(operations, jdbc, entityType, visibleOnly, confinement);
    }

    /**
     * Writes the entity over its stored row, leaving a soft-deleted row unwritten.
     *
     * <p>
     * The row is locked by its identifier alone (and, for a writer created with {@link #confinedToVisible}, only
     * while it is not soft-deleted) and then written through {@link JdbcAggregateOperations#update(Object)}. The
     * version is deliberately not part of the locking read: an entity with a version property is checked by Spring
     * Data's own optimistic locking, which fails the write with its usual exception, so a stale replacement reads as
     * the conflict it is and not as an absent row.
     * </p>
     *
     * {@snippet :
     *
     * Optional<NoteEntity> replaced = writer.replace(note.toBuilder().title("renamed").build());
     * }
     *
     * @param  entity the replacement, carrying the identifier of the row it replaces.
     * @return        the written entity, or empty when no row (visible, for a confined writer) has the identifier.
     */
    public Optional<E> replace(final E entity) {

        final RelationalPersistentEntity<?> mapped = mappedEntity();
        final Object id = mapped.getIdentifierAccessor(entity).getRequiredIdentifier();

        if (!JdbcRowLock.lock(jdbc, mapped, id, null,
            confined(mapped, JdbcFilterSql.render(mapped, FilterRequest.empty())))) {

            return Optional.empty();
        }
        return Optional.of(operations.update(withStoredVersion(entity)));
    }

    /**
     * Writes the entity over its stored row while the row matches the
     * condition.
     *
     * {@snippet :
     *
     * Optional<JobEntity> claimed = writer.updateIf(job.toBuilder().state("RUNNING").build(), pending);
     * }
     *
     * @param  entity   the replacement, carrying the identifier of the row it
     *                  replaces.
     * @param  expected what the stored row must still match; an empty filter
     *                  only requires the row to exist.
     * @return          the written entity (with its next version, when
     *                  versioned), or empty when no row matched.
     */
    public Optional<E> updateIf(final E entity, final FilterRequest expected) {

        final RelationalPersistentEntity<?> mapped = mappedEntity();
        return updateIf(mapped, entity, confined(mapped, JdbcFilterSql.render(mapped, expected)));
    }

    /**
     * Writes the entity over its stored row while the row matches the
     * condition and lies within the subject's scope.
     *
     * <p>
     * The scope joins the locking read as a conjunct of the whole condition, so
     * a row the subject may not change is simply one that does not match — the
     * write affects nothing and returns empty, exactly as for an absent id,
     * without revealing that the row exists.
     * </p>
     *
     * {@snippet :
     *
     * Optional<NoteEntity> renamed = writer.updateIf(note, unlocked, ownership.writableScope(), ownedRows);
     * }
     *
     * @param  entity   the replacement, carrying the identifier of the
     *                  row it replaces.
     * @param  expected what the stored row must still match.
     * @param  scope    the rows the subject may change.
     * @param  rows     the owned-row access deciding which rows are in scope.
     * @return          the written entity, or empty when no row in scope
     *                  matched.
     */
    public Optional<E> updateIf(
        final E entity, final FilterRequest expected, final OwnershipScope scope, final JdbcOwnedRows<E> rows) {

        final RelationalPersistentEntity<?> mapped = mappedEntity();
        return updateIf(mapped, entity,
            confined(mapped, rows.restrict(JdbcFilterSql.render(mapped, expected), mapped, scope)));
    }

    private Optional<E> updateIf(
        final RelationalPersistentEntity<?> mapped, final E entity, final JdbcFilterSql condition) {

        final Object id = mapped.getIdentifierAccessor(entity).getRequiredIdentifier();

        if (!JdbcRowLock.lock(jdbc, mapped, id, versionOf(mapped, entity), condition)) {

            return Optional.empty();
        }
        return Optional.of(operations.update(withStoredVersion(entity)));
    }

    /**
     * Writes only the named properties of the entity over its stored row while the row matches the condition.
     *
     * <p>
     * The row is locked under the condition exactly as {@link #updateIf(Object, FilterRequest)} locks it, then
     * the stored row is read — under that lock, so it is the row as the condition saw it — the named properties
     * are copied onto it and it is written through Spring Data JDBC's update. Every column not named keeps
     * the value it holds, including one a concurrent writer changed after the caller read the entity. The id,
     * the version, a column the store only inserts and a property that is not a plain column cannot be named.
     * For an entity with a version property the stored version must equal the entity's (when it carries one)
     * and the write advances it.
     * </p>
     *
     * {@snippet :
     *
     * Optional<TokenEntity> revoked
     *     = writer.updateFieldsIf(token.toBuilder().revokedAt(now).build(), Set.of("revokedAt"), unrevoked);
     * }
     *
     * @param  entity   carries the identifier of the row and the new values of the named properties.
     * @param  fields   the names of the mapped properties to write; never empty.
     * @param  expected what the stored row must still match; an empty filter only requires the row to exist.
     * @return          the row as written, or empty when no row matched.
     */
    public Optional<E> updateFieldsIf(final E entity, final Set<String> fields, final FilterRequest expected) {

        final RelationalPersistentEntity<?> mapped = mappedEntity();
        return updateFieldsIf(mapped, entity, fields, confined(mapped, JdbcFilterSql.render(mapped, expected)));
    }

    /**
     * Writes only the named properties while the row matches the condition and lies within the subject's scope.
     *
     * <p>
     * The scope joins the locking read as a conjunct of the whole condition, as for
     * {@link #updateIf(Object, FilterRequest, OwnershipScope, JdbcOwnedRows)}: a row the subject may not change
     * is one that does not match.
     * </p>
     *
     * {@snippet :
     *
     * Optional<NoteEntity> renamed
     *     = writer.updateFieldsIf(note, Set.of("title"), unlocked, ownership.writableScope(), ownedRows);
     * }
     *
     * @param  entity   carries the identifier of the row and the new values of the named properties.
     * @param  fields   the names of the mapped properties to write; never empty.
     * @param  expected what the stored row must still match.
     * @param  scope    the rows the subject may change.
     * @param  rows     the owned-row access deciding which rows are in scope.
     * @return          the row as written, or empty when no row in scope matched.
     */
    public Optional<E> updateFieldsIf(
        final E entity, final Set<String> fields, final FilterRequest expected, final OwnershipScope scope,
        final JdbcOwnedRows<E> rows) {

        final RelationalPersistentEntity<?> mapped = mappedEntity();
        return updateFieldsIf(mapped, entity, fields,
            confined(mapped, rows.restrict(JdbcFilterSql.render(mapped, expected), mapped, scope)));
    }

    private Optional<E> updateFieldsIf(
        final RelationalPersistentEntity<?> mapped, final E entity, final Set<String> fields,
        final JdbcFilterSql condition) {

        final Set<RelationalPersistentProperty> selection = RelationalFieldSelection.of(mapped, fields);
        final Object id = mapped.getIdentifierAccessor(entity).getRequiredIdentifier();

        if (!JdbcRowLock.lock(jdbc, mapped, id, versionOf(mapped, entity), condition)) {

            return Optional.empty();
        }
        final E stored = operations.findById(id, entityType);

        if (stored == null) {

            return Optional.empty();
        }
        final PersistentPropertyAccessor<E> target = mapped.getPropertyAccessor(stored);
        final PersistentPropertyAccessor<E> source = mapped.getPropertyAccessor(entity);

        for (final RelationalPersistentProperty property: selection) {

            target.setProperty(property, source.getProperty(property));
        }
        return Optional.of(operations.update(target.getBean()));
    }

    /**
     * Completes an entity that names no version with the version its stored row holds.
     *
     * <p>
     * A generated adapter builds the replacement from a domain model, which omits the version, so the entity reaches
     * the write with a {@code null} one. Spring Data JDBC writes such an entity without a version check and without a
     * known previous version, so successive writes would all store the same next version and a client could not tell
     * two representations apart by their {@code ETag}. Carrying the stored version makes the write a real optimistic
     * update: it advances the version, and fails with Spring Data's own optimistic-locking exception when another
     * writer moved the row in between. A version the entity does name is an expectation, never replaced; an entity
     * whose type has no version property, or whose row is not stored, is returned as it is.
     * </p>
     *
     * {@snippet :
     *
     * template.update(writer.withStoredVersion(note.toBuilder().title("renamed").build()));
     * }
     *
     * @param  entity the entity about to be written over its stored row.
     * @return        the entity holding the stored version when it named none, otherwise the entity unchanged.
     */
    public E withStoredVersion(final E entity) {

        final RelationalPersistentEntity<?> mapped = mappedEntity();
        final RelationalPersistentProperty versionProperty = mapped.getVersionProperty();
        E completed = entity;

        if (versionProperty != null) {

            final PersistentPropertyAccessor<E> target = mapped.getPropertyAccessor(entity);
            final E stored = storedRowOf(mapped, entity, target.getProperty(versionProperty));

            if (stored != null) {

                target.setProperty(versionProperty, mapped.getPropertyAccessor(stored).getProperty(versionProperty));
                completed = target.getBean();
            }
        }
        return completed;
    }

    // The stored row, but only for an entity that names no version: a named one is an expectation the write checks.
    private @Nullable
        E storedRowOf(final RelationalPersistentEntity<?> mapped, final E entity, final @Nullable Object namedVersion) {

        if (namedVersion != null) {

            return null;
        }
        return operations.findById(mapped.getIdentifierAccessor(entity).getRequiredIdentifier(), entityType);
    }

    private JdbcFilterSql confined(final RelationalPersistentEntity<?> mapped, final JdbcFilterSql condition) {

        if (visibleOnly) {

            return tenancy.restrict(condition.visibleOnly(mapped), mapped);
        }
        return tenancy.restrict(condition, mapped);
    }

    private static @Nullable Object versionOf(final RelationalPersistentEntity<?> mapped, final Object entity) {

        final RelationalPersistentProperty versionProperty = mapped.getVersionProperty();

        if (versionProperty == null) {

            return null;
        }
        return mapped.getPropertyAccessor(entity).getProperty(versionProperty);
    }

    private RelationalPersistentEntity<?> mappedEntity() {

        return operations.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);
    }
}
