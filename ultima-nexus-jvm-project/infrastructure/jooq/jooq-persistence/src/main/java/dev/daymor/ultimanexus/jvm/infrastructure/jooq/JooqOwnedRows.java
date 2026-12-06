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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Renders an {@link OwnershipScope} as the jOOQ condition selecting exactly
 * the rows a subject may reach.
 *
 * <p>
 * The jOOQ peer of the relational owner criteria the Spring Data JDBC and
 * R2DBC backends narrow with, and it answers every scope the same way: a
 * closed scope matches no row, a scope bound to nobody matches the shared
 * rows, and a bound scope matches the subject's own rows plus the shared ones
 * when it reads them. A generated jOOQ output adapter joins this condition to
 * every by-id statement and hands it to the query executor as the restriction
 * of every filtered read.
 * </p>
 *
 * <p>
 * jOOQ composes conditions as a tree, not as text, so
 * {@code filter.and(owner)} keeps the owner condition a conjunct of the whole
 * filter even when the filter is a disjunction — the rendered SQL carries the
 * parentheses that make it so.
 * </p>
 *
 * {@snippet :
 *
 * Condition mine = JooqOwnedRows.scoped(Tables.NOTE.OWNER, OwnershipScope.ownedAndShared("alice"));
 *
 * Optional<NoteEntity> note
 *     = dsl.selectFrom(Tables.NOTE).where(Tables.NOTE.ID.eq(id).and(mine)).fetchOptionalInto(NoteEntity.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    JooqQueryExecutor
 * @since  0.9.0
 */
@SuppressWarnings("PMD.TooManyMethods")
public final class JooqOwnedRows {

    /** The owner-field argument's name, for the null checks the entry points share. */
    private static final String OWNER_FIELD_ARG = "ownerField";

    /** The parent owner argument's name, for the null checks the parent-reaching methods share. */
    private static final String PARENT_OWNER_ARG = "parentOwner";

    /** The table argument's name, for the null checks the table-taking methods share. */
    private static final String TABLE_ARG = "table";

    /** The DSL-context argument's name. */
    private static final String DSL_ARG = "dsl";

    /** The condition argument's name. */
    private static final String CONDITION_ARG = "condition";

    /** The identifier-column argument's name. */
    private static final String ID_FIELD_ARG = "idField";

    /** The scope argument's name. */
    private static final String SCOPE_ARG = "scope";

    private JooqOwnedRows() {

        // Not instantiable
    }

    /**
     * Returns the condition selecting the rows in scope, for an entity whose rows
     * cannot be published.
     *
     * @param  ownerField the column holding a row's owner.
     * @param  scope      the rows the subject may reach.
     * @return            the owner condition, never {@code null}.
     */
    public static Condition scoped(final Field<?> ownerField, final OwnershipScope scope) {

        Objects.requireNonNull(ownerField, OWNER_FIELD_ARG);
        Objects.requireNonNull(scope, SCOPE_ARG);

        return anyOf(reachable(ownerField, scope));
    }

    /**
     * Returns the condition selecting the rows in scope, including the rows
     * other subjects published when the scope reads them.
     *
     * {@snippet :
     *
     * Condition readable = JooqOwnedRows.scoped(Tables.PLAYLIST.OWNER, Tables.PLAYLIST.SHARED,
     *     OwnershipScope.ownedOnly("alice").withPublished());
     * }
     *
     * @param  ownerField     the column holding a row's owner.
     * @param  publishedField the column holding the published flag.
     * @param  scope          the rows the subject may reach.
     * @return                the owner condition, never {@code null}.
     */
    public static
        Condition scoped(final Field<?> ownerField, final Field<Boolean> publishedField, final OwnershipScope scope) {

        Objects.requireNonNull(ownerField, OWNER_FIELD_ARG);
        Objects.requireNonNull(publishedField, "publishedField");
        Objects.requireNonNull(scope, SCOPE_ARG);
        final List<Condition> reachable = reachable(ownerField, scope);

        if (scope.includesPublished()) {

            reachable.add(publishedField.isTrue());
        }

        return anyOf(reachable);
    }

    /**
     * The condition admitting the rows in scope, including the rows naming the subject in a second-subject column
     * and the rows other subjects granted the subject.
     *
     * <p>
     * The identifier column is what a read grant is matched against: the scope carries the identifiers of the
     * granted rows, resolved once per request, and they reach the row by {@code id IN (...)}. A column that does
     * not apply (an entity that cannot be published, or has no second subject) is passed as {@code null}.
     * </p>
     *
     * {@snippet :
     *
     * Condition mine = JooqOwnedRows.scoped(Tables.SHARE.OWNER, null, Tables.SHARE.INVITEE, Tables.SHARE.ID, scope);
     * }
     *
     * @param  ownerField     the owner column.
     * @param  publishedField the published-flag column, {@code null} when rows cannot be published.
     * @param  partyField     the second-subject column, {@code null} when the entity has none.
     * @param  idField        the identifier column the granted identifiers are matched against.
     * @param  scope          the rows the subject may reach.
     * @return                the condition, never {@code null}.
     */
    public static Condition scoped(
        final Field<?> ownerField, final @Nullable Field<Boolean> publishedField, final @Nullable Field<?> partyField,
        final Field<?> idField, final OwnershipScope scope) {

        Objects.requireNonNull(ownerField, OWNER_FIELD_ARG);
        Objects.requireNonNull(idField, ID_FIELD_ARG);
        Objects.requireNonNull(scope, SCOPE_ARG);
        final List<Condition> reachable = reachable(ownerField, scope);

        addNamedSubjects(reachable, partyField, idField, scope);

        if (publishedField != null && scope.includesPublished()) {

            reachable.add(publishedField.isTrue());
        }

        return anyOf(reachable);
    }

    /**
     * The condition narrowing a child to the rows whose parent the scope reaches, the parent's second subject and
     * the grants on the parent included.
     *
     * @param  <K>             the key type.
     * @param  foreignKey      the child's foreign-key column.
     * @param  parentTable     the parent table.
     * @param  parentId        the parent's identifier column.
     * @param  parentOwner     the parent's owner column.
     * @param  parentPublished the parent's published column, {@code null} when it cannot be published.
     * @param  parentParty     the parent's second-subject column, {@code null} when it has none.
     * @param  scope           the rows the subject may reach.
     * @return                 the condition.
     */
    public static <K> Condition throughParent(
        final Field<K> foreignKey, final Table<?> parentTable, final Field<K> parentId, final Field<?> parentOwner,
        final @Nullable Field<Boolean> parentPublished, final @Nullable Field<?> parentParty,
        final OwnershipScope scope) {

        Objects.requireNonNull(parentOwner, PARENT_OWNER_ARG);

        return reachingParent(foreignKey, parentTable, parentId,
            scoped(parentOwner, parentPublished, parentParty, parentId, scope));
    }

    /**
     * The condition admitting the rows whose parent the scope reaches, for an
     * entity owned through that parent.
     *
     * <p>
     * The parent is selected by a correlated {@code EXISTS} on its own table with
     * the parent's own owner condition, so the entity needs no owner column of its
     * own and the whole decision stays in the one statement that reads or changes
     * the row.
     * </p>
     *
     * {@snippet :
     *
     * Condition mine = JooqOwnedRows.throughParent(Tables.STEP.REMINDER_ID, Tables.REMINDER, Tables.REMINDER.ID,
     *     Tables.REMINDER.OWNER, scope);
     * }
     *
     * @param  <K>         the key type the child's foreign key and the parent's identifier share.
     * @param  foreignKey  the child's column holding the parent's identifier.
     * @param  parentTable the parent's table.
     * @param  parentId    the parent's identifier column.
     * @param  parentOwner the parent's owner column.
     * @param  scope       the parent rows the subject may reach.
     * @return             the condition on the child's rows.
     */
    public static <K> Condition throughParent(
        final Field<K> foreignKey, final Table<?> parentTable, final Field<K> parentId, final Field<?> parentOwner,
        final OwnershipScope scope) {

        Objects.requireNonNull(parentOwner, PARENT_OWNER_ARG);

        return reachingParent(foreignKey, parentTable, parentId, scoped(parentOwner, scope));
    }

    /**
     * The condition admitting the rows whose parent the scope reaches, for a
     * parent that lets its owner publish rows.
     *
     * {@snippet :
     *
     * Condition visible = JooqOwnedRows.throughParent(STEP.LIST_ID, LIST, LIST.ID, LIST.OWNER, LIST.PUBLISHED, scope);
     * }
     *
     * @param  <K>             the key type the child's foreign key and the parent's identifier share.
     * @param  foreignKey      the child's column holding the parent's identifier.
     * @param  parentTable     the parent's table.
     * @param  parentId        the parent's identifier column.
     * @param  parentOwner     the parent's owner column.
     * @param  parentPublished the parent's published flag column.
     * @param  scope           the parent rows the subject may reach.
     * @return                 the condition on the child's rows.
     */
    public static <K> Condition throughParent(
        final Field<K> foreignKey, final Table<?> parentTable, final Field<K> parentId, final Field<?> parentOwner,
        final Field<Boolean> parentPublished, final OwnershipScope scope) {

        Objects.requireNonNull(parentOwner, PARENT_OWNER_ARG);
        Objects.requireNonNull(parentPublished, "parentPublished");

        return reachingParent(foreignKey, parentTable, parentId, scoped(parentOwner, parentPublished, scope));
    }

    /**
     * Whether a parent row exists within a condition on the parent's own columns.
     *
     * <p>
     * Passed the parent's writable condition, this is the gate a create, a
     * replacement or a patch of an entity owned through a parent checks first: the
     * body names any parent at all, and the row would otherwise be filed under one
     * the caller may not change.
     * </p>
     *
     * {@snippet :
     *
     * boolean writable = JooqOwnedRows.parentReachable(dsl, Tables.REMINDER, Tables.REMINDER.ID, parentId,
     *     JooqOwnedRows.scoped(Tables.REMINDER.OWNER, scope.writable()));
     * }
     *
     * @param  <K>         the parent's key type.
     * @param  dsl         the context the lookup runs in.
     * @param  parentTable the parent's table.
     * @param  parentId    the parent's identifier column.
     * @param  id          the identifier the child's body names as its parent.
     * @param  inScope     the condition the parent must satisfy.
     * @return             {@code true} when the parent exists within the condition.
     */
    public static <K> boolean parentReachable(
        final DSLContext dsl, final Table<?> parentTable, final Field<K> parentId, final Object id,
        final Condition inScope) {

        return rowInScope(dsl, parentTable, parentId, id, inScope);
    }

    /**
     * Whether the row a write references exists within a condition on its own columns.
     *
     * <p>
     * A write names the row it points at by identifier alone, so the lookup is
     * narrowed by the referenced entity's own read scope: a row private to another
     * subject is answered exactly as one that does not exist.
     * </p>
     *
     * {@snippet :
     *
     * boolean readable = JooqOwnedRows.rowInScope(dsl, Tables.PLAYLIST, Tables.PLAYLIST.ID, playlistId,
     *     JooqOwnedRows.scoped(Tables.PLAYLIST.OWNER, scope));
     * }
     *
     * @param  <K>     the referenced row's key type.
     * @param  dsl     the context the lookup runs in.
     * @param  table   the referenced entity's table.
     * @param  idField the referenced entity's identifier column.
     * @param  id      the identifier the write names.
     * @param  inScope the condition the referenced row must satisfy.
     * @return         {@code true} when the row exists within the condition.
     */
    public static <K> boolean rowInScope(
        final DSLContext dsl, final Table<?> table, final Field<K> idField, final Object id, final Condition inScope) {

        Objects.requireNonNull(dsl, DSL_ARG);
        Objects.requireNonNull(id, "id");

        return dsl.fetchExists(table, idField.eq(DSL.val(id, idField)).and(inScope));
    }

    /**
     * Removes every row matching the condition.
     *
     * {@snippet :
     *
     * long removed = JooqOwnedRows.erase(dsl, Tables.STEP, JooqOwnedRows.throughParent(Tables.STEP.REMINDER_ID,
     *     Tables.REMINDER, Tables.REMINDER.ID, Tables.REMINDER.OWNER, OwnershipScope.ownedOnly("alice")));
     * }
     *
     * @param  dsl       the context of the surrounding transaction.
     * @param  table     the table the rows live in.
     * @param  condition which rows to remove.
     * @return           how many rows were removed.
     */
    public static long erase(final DSLContext dsl, final Table<?> table, final Condition condition) {

        Objects.requireNonNull(dsl, DSL_ARG);
        Objects.requireNonNull(table, TABLE_ARG);
        Objects.requireNonNull(condition, CONDITION_ARG);

        return dsl.deleteFrom(table).where(condition).execute();
    }

    /**
     * Deletes every row the owner owns, in the surrounding transaction.
     *
     * {@snippet :
     *
     * long removed = JooqOwnedRows.erase(dsl, Tables.NOTE, Tables.NOTE.OWNER, "alice");
     * }
     *
     * @param  dsl        the context bound to the surrounding transaction.
     * @param  table      the owned table.
     * @param  ownerField the column holding a row's owner.
     * @param  owner      the owner value the rows carry.
     * @return            how many rows were deleted.
     */
    public static
        long erase(final DSLContext dsl, final Table<?> table, final Field<?> ownerField, final Object owner) {

        Objects.requireNonNull(dsl, DSL_ARG);
        Objects.requireNonNull(table, TABLE_ARG);
        Objects.requireNonNull(owner, "owner");

        return dsl.deleteFrom(table).where(scoped(ownerField, OwnershipScope.ownedOnly(owner))).execute();
    }

    /**
     * Reads the ids of every row matching the condition, so work that hangs off them, such as stored files,
     * can be removed before the rows go.
     *
     * {@snippet :
     *
     * List<UUID> ids = JooqOwnedRows.ids(dsl, Tables.NOTE, Tables.NOTE.ID, Tables.NOTE.OWNER.eq("alice"));
     * }
     *
     * @param  <K>       the id type.
     * @param  dsl       the context of the surrounding transaction.
     * @param  table     the table the rows live in.
     * @param  idField   the primary-key column.
     * @param  condition which rows to read.
     * @return           the ids of the matching rows.
     */
    public static <
        K> List<K> ids(final DSLContext dsl, final Table<?> table, final Field<K> idField, final Condition condition) {

        Objects.requireNonNull(dsl, DSL_ARG);
        Objects.requireNonNull(table, TABLE_ARG);
        Objects.requireNonNull(idField, ID_FIELD_ARG);
        Objects.requireNonNull(condition, CONDITION_ARG);

        return List.copyOf(dsl.select(idField).from(table).where(condition).fetch(idField));
    }

    private static <K> Condition reachingParent(
        final Field<K> foreignKey, final Table<?> parentTable, final Field<K> parentId, final Condition parentInScope) {

        return DSL.exists(DSL.selectOne().from(parentTable).where(parentId.eq(foreignKey)).and(parentInScope));
    }

    private static List<Condition> reachable(final Field<?> ownerField, final OwnershipScope scope) {

        final List<Condition> reachable = new ArrayList<>();
        final Object owner = scope.owner();

        if (owner != null && !scope.excludesOwner()) {

            reachable.add(equalTo(ownerField, owner));
        }

        if (scope.includesShared()) {

            reachable.add(ownerField.isNull());
        }

        return reachable;
    }

    private static void addNamedSubjects(
        final List<Condition> reachable, final @Nullable Field<?> partyField, final Field<?> idField,
        final OwnershipScope scope) {

        final Object owner = scope.owner();

        if (owner != null && scope.includesParty() && partyField != null) {

            reachable.add(equalTo(partyField, owner));
        }

        if (!scope.grantedIds().isEmpty()) {

            reachable.add(inGranted(idField, scope.grantedIds()));
        }
    }

    private static <T> Condition inGranted(final Field<T> idField, final List<Object> granted) {

        final List<Field<T>> values = new ArrayList<>(granted.size());

        for (final Object id: granted) {

            values.add(DSL.val(id, idField));
        }
        return idField.in(values);
    }

    private static Condition anyOf(final List<Condition> reachable) {

        if (reachable.isEmpty()) {

            return DSL.falseCondition();
        }

        return DSL.or(reachable);
    }

    // The scope carries the owner as an Object because one resolver serves every owned entity; binding it as
    // a parameter of the column's own type makes jOOQ convert it, or fail, rather than compare mismatched types.
    private static <T> Condition equalTo(final Field<T> field, final Object owner) {

        return field.eq(DSL.val(owner, field));
    }
}
