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

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalOwnershipCriteria;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.SqlIdentifiers;

/**
 * Addresses an owned entity's rows through Spring Data JDBC only within a
 * subject's scope.
 *
 * <p>
 * {@link JdbcAggregateOperations#findById(Object, Class)},
 * {@code existsById} and {@code deleteById} take no predicate, so a row
 * reached through them is anybody's. A generated JDBC output adapter for an
 * entity declaring row ownership addresses its rows through this class
 * instead: every lookup by id carries the owner criteria of the scope it is
 * given, and {@link #restriction(OwnershipScope)} hands the filtered reads
 * the same criteria to join to the caller's filter.
 * </p>
 *
 * <p>
 * The owner criteria come from {@link RelationalOwnershipCriteria}, the
 * rendering the reactive relational backend narrows with too, so the two
 * backends cannot disagree about which rows a subject reaches. The owner is
 * named by its mapped property, which Spring Data JDBC resolves to the column
 * with the mapping's own quoting.
 * </p>
 *
 * <p>
 * An entity owned through a parent has no owner column of its own, so its rows are
 * reached through {@link #throughParent}: the parent rows the scope reaches are
 * resolved first, with the parent's own owner criteria, and the entity is narrowed
 * to the rows pointing at them by foreign key. Spring Data's criteria have no
 * sub-select; the raw statements the aggregate and conditional writes render do,
 * and they use one.
 * </p>
 *
 * {@snippet :
 *
 * JdbcOwnedRows<NoteEntity> rows = new JdbcOwnedRows<>(template, jdbc, NoteEntity.class, "owner", "");
 *
 * Optional<NoteEntity> mine = rows.findById(id, OwnershipScope.ownedAndShared("alice"));
 *
 * boolean mayDelete = rows.existsById(id, OwnershipScope.ownedAndShared("alice").writable());
 * }
 *
 * @param  <E> the mapped entity type rows are read into.
 * @author     Malcolm Rozé
 * @see        RelationalOwnershipCriteria
 * @see        JdbcQueryExecutor
 * @since      0.9.0
 */
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.UseObjectForClearerAPI", "checkstyle:ParameterNumber"
})
public final class JdbcOwnedRows<E> {

    /** The owner argument's name, for the null checks every owner-taking method shares. */
    private static final String OWNER_ARG = "owner";

    /** The aggregate operations argument's name, for the null checks both constructors share. */
    private static final String AGGREGATE_OPERATIONS_ARG = "aggregateOperations";

    /** The named-parameter operations argument's name, for the null checks both constructors share. */
    private static final String JDBC_OPERATIONS_ARG = "jdbcOperations";

    /** The entity class argument's name, for the null checks both constructors share. */
    private static final String ENTITY_CLASS_ARG = "entityClass";

    /** The id property every generated JDBC entity maps. */
    private static final String ID_PROPERTY = "id";

    /** The blocking Spring Data JDBC entry point. */
    private final JdbcAggregateOperations operations;

    /** The named-parameter operations a row is locked through. */
    private final NamedParameterJdbcOperations jdbc;

    /** The mapped entity class rows are read into. */
    private final Class<E> entityType;

    /** The mapped property holding a row's owner. */
    private final String ownerColumnProperty;

    /** The mapped property holding the published flag, empty when rows cannot be published. */
    private final String publishedColumnProperty;

    /** The mapped property holding the second subject, empty when the entity has none. */
    private final String partyColumnProperty;

    /** The parent whose rows decide which of this entity's rows are reachable, {@code null} when owned directly. */
    private final @Nullable Parent parent;

    /** The tenancy confining a tenant-scoped entity's rows to the current tenant's. */
    private final JdbcTenancy tenancy;

    /**
     * Creates the owned-row access for one entity.
     *
     * @param aggregateOperations the blocking Spring Data JDBC entry point.
     * @param jdbcOperations      the named-parameter operations a row is locked through.
     * @param entityClass         the mapped entity class rows are read into.
     * @param owner               the mapped property holding a row's owner.
     * @param published           the mapped property holding the published flag,
     *                            empty when rows cannot be published.
     */
    public JdbcOwnedRows(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Class<E> entityClass, final String owner, final String published) {

        this(aggregateOperations, jdbcOperations, entityClass, owner, published, "");
    }

    /**
     * Creates the owned-row access for one entity that has a second subject.
     *
     * @param aggregateOperations the blocking Spring Data JDBC entry point.
     * @param jdbcOperations      the named-parameter operations a row is locked through.
     * @param entityClass         the mapped entity class rows are read into.
     * @param owner               the mapped property holding a row's owner.
     * @param published           the mapped property holding the published flag, empty when rows cannot be
     *                            published.
     * @param party               the mapped property holding the second subject ({@code alsoReadableBy}), empty
     *                            when the entity has none.
     */
    public JdbcOwnedRows(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Class<E> entityClass, final String owner, final String published, final String party) {

        this(
            aggregateOperations, jdbcOperations, entityClass, new Columns(Objects.requireNonNull(owner, OWNER_ARG),
                Objects.requireNonNull(published, "published"), Objects.requireNonNull(party, "party")),
            null, JdbcTenancy.none());
    }

    private JdbcOwnedRows(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Class<E> entityClass, final Columns columns, final @Nullable Parent owningParent,
        final JdbcTenancy confinement) {

        this.tenancy = Objects.requireNonNull(confinement, "confinement");
        this.operations = confinement.confine(Objects.requireNonNull(aggregateOperations, AGGREGATE_OPERATIONS_ARG));
        this.jdbc = Objects.requireNonNull(jdbcOperations, JDBC_OPERATIONS_ARG);
        this.entityType = Objects.requireNonNull(entityClass, ENTITY_CLASS_ARG);
        this.ownerColumnProperty = columns.owner();
        this.publishedColumnProperty = columns.published();
        this.partyColumnProperty = columns.party();
        this.parent = owningParent;
    }

    /**
     * Returns this access confining a tenant-scoped entity's rows to the current tenant's, on top of the scope
     * each call is given.
     *
     * <p>
     * Every lookup and lock then carries the tenant predicate as well as the owner criteria, so a row of another
     * tenant is answered exactly as an absent one even to its owner. Without it the access refuses a
     * tenant-scoped entity rather than reach a row of any tenant.
     * </p>
     *
     * {@snippet :
     *
     * JdbcOwnedRows<NoteEntity> rows
     *     = new JdbcOwnedRows<>(template, jdbc, NoteEntity.class, "owner", "").confinedTo(tenancy);
     * }
     *
     * @param  confinement the tenancy of the entity.
     * @return             the confined access.
     */
    public JdbcOwnedRows<E> confinedTo(final JdbcTenancy confinement) {

        return new JdbcOwnedRows<>(operations, jdbc, entityType,
            new Columns(ownerColumnProperty, publishedColumnProperty, partyColumnProperty), parent, confinement);
    }

    /**
     * Creates the owned-row access for an entity owned through its parent.
     *
     * {@snippet :
     *
     * JdbcOwnedRows<CallEntity> rows
     *     = JdbcOwnedRows.throughParent(template, jdbc, CallEntity.class, BerthEntity.class, "berth", "owner", "");
     * }
     *
     * @param  <E>                     the mapped entity type rows are read into.
     * @param  aggregateOperations     the blocking Spring Data JDBC entry point.
     * @param  jdbcOperations          the named-parameter operations a row is locked through.
     * @param  entityClass             the mapped entity class rows are read into.
     * @param  parentClass             the parent's mapped entity class.
     * @param  foreignKeyProperty      the entity's mapped property pointing at the parent.
     * @param  parentOwnerProperty     the parent's mapped property holding its owner.
     * @param  parentPublishedProperty the parent's mapped property holding its published flag,
     *                                 empty when its rows cannot be published.
     * @return                         the owned-row access.
     */
    public static <E> JdbcOwnedRows<E> throughParent(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Class<E> entityClass, final Class<?> parentClass, final String foreignKeyProperty,
        final String parentOwnerProperty, final String parentPublishedProperty) {

        return throughParent(aggregateOperations, jdbcOperations, entityClass, parentClass, foreignKeyProperty,
            parentOwnerProperty, parentPublishedProperty, "");
    }

    /**
     * Creates the access for an entity owned through a parent that has a second subject.
     *
     * @param  <E>                     the mapped entity type.
     * @param  aggregateOperations     the blocking Spring Data JDBC entry point.
     * @param  jdbcOperations          the named-parameter operations a row is locked through.
     * @param  entityClass             the mapped entity class rows are read into.
     * @param  parentClass             the mapped parent class.
     * @param  foreignKeyProperty      the mapped property pointing at the parent.
     * @param  parentOwnerProperty     the parent's mapped property holding its owner.
     * @param  parentPublishedProperty the parent's mapped property holding the published flag.
     * @param  parentPartyProperty     the parent's mapped property holding its second subject.
     * @return                         the access.
     */
    public static <E> JdbcOwnedRows<E> throughParent(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Class<E> entityClass, final Class<?> parentClass, final String foreignKeyProperty,
        final String parentOwnerProperty, final String parentPublishedProperty, final String parentPartyProperty) {

        return new JdbcOwnedRows<>(aggregateOperations, jdbcOperations, entityClass, new Columns("", "", ""),
            new Parent(Objects.requireNonNull(parentClass, "parentClass"),
                Objects.requireNonNull(foreignKeyProperty, "foreignKeyProperty"),
                Objects.requireNonNull(parentOwnerProperty, "parentOwnerProperty"),
                Objects.requireNonNull(parentPublishedProperty, "parentPublishedProperty"),
                Objects.requireNonNull(parentPartyProperty, "parentPartyProperty")),
            JdbcTenancy.none());
    }

    /**
     * Narrows a rendered statement to the rows in scope, for the executors that
     * render their own SQL.
     *
     * <p>
     * Both sides are parenthesised, so a filter combining its criteria with
     * {@code OR} cannot reach past the scope. An entity owned through a parent is
     * narrowed by a sub-select on the parent's table.
     * </p>
     *
     * @param  rendered the statement's rendered filter.
     * @param  mapped   the entity the statement addresses.
     * @param  scope    the rows the subject may reach.
     * @return          the narrowed fragment.
     */
    JdbcFilterSql
        restrict(final JdbcFilterSql rendered, final RelationalPersistentEntity<?> mapped, final OwnershipScope scope) {

        if (parent == null) {

            return rendered.ownedBy(mapped, scope, ownerColumnProperty, publishedColumnProperty, partyColumnProperty);
        }

        return rendered.ownedThrough(mapped, scope, parent.foreignKeyProperty(), mappedParent(parent),
            parent.ownerProperty(), parent.publishedProperty(), parent.partyProperty());
    }

    /**
     * Whether the parent a child names is one the scope reaches.
     *
     * <p>
     * Passed the writable scope, this is the gate a create, a replacement or a
     * patch of an entity owned through a parent checks first: the body names
     * any parent at all, and the row would otherwise be filed under one the
     * caller may not change.
     * </p>
     *
     * {@snippet :
     *
     * boolean writable = ownedRows.parentReachable(parentId, scope.writable());
     * }
     *
     * @param  parentId the identifier the child's body names as its parent.
     * @param  scope    the rows of the parent the subject may reach.
     * @return          {@code true} when the parent exists in scope.
     */
    public boolean parentReachable(final Object parentId, final OwnershipScope scope) {

        final Parent owning = Objects.requireNonNull(parent, "an entity owned through a parent");

        return reachable(operations, owning.type(), parentId, scope, owning.ownerProperty(), owning.publishedProperty(),
            owning.partyProperty());
    }

    /**
     * Whether the row a write references is one the scope reads.
     *
     * <p>
     * A write names the row it points at by identifier alone, so the lookup is
     * narrowed by the referenced entity's own declaration: a row that is private
     * to another subject is answered exactly as one that does not exist.
     * </p>
     *
     * {@snippet :
     *
     * boolean readable = JdbcOwnedRows.readable(template, PlaylistEntity.class, playlistId, scope, policy);
     * }
     *
     * @param  operations the Spring Data JDBC entry point.
     * @param  targetType the referenced entity's class.
     * @param  id         the identifier the write names.
     * @param  scope      the rows of the referenced entity the subject may read.
     * @param  policy     the referenced entity's own ownership declaration.
     * @return            {@code true} when the row exists in scope.
     */
    public static boolean readable(
        final JdbcAggregateOperations operations, final Class<?> targetType, final Object id,
        final OwnershipScope scope, final OwnershipPolicy policy) {

        Objects.requireNonNull(policy, "policy");

        return reachable(Objects.requireNonNull(operations, "operations"), targetType, id, scope,
            policy.ownerProperty(), policy.publishedProperty(), policy.partyAttribute());
    }

    private static boolean reachable(
        final JdbcAggregateOperations operations, final Class<?> type, final Object id, final OwnershipScope scope,
        final String ownerProperty, final String publishedProperty, final String partyProperty) {

        final Criteria byId = Criteria.where(ID_PROPERTY).is(Objects.requireNonNull(id, "id"));

        return operations.exists(
            Query.query(RelationalOwnershipCriteria.and(byId, scope, ownerProperty, publishedProperty, partyProperty)),
            type);
    }

    /**
     * Returns the criteria selecting exactly the rows in scope, for a
     * filtered read to join to the caller's filter.
     *
     * {@snippet :
     *
     * Page<NoteEntity> page = queryExecutor.findAll(filter, ownedRows.restriction(scope), query);
     * }
     *
     * @param  scope the rows the subject may reach.
     * @return       the owner criteria, never {@code null}.
     */
    public Criteria restriction(final OwnershipScope scope) {

        if (parent == null) {

            return RelationalOwnershipCriteria.scoped(scope, ownerColumnProperty, publishedColumnProperty,
                partyColumnProperty);
        }

        return reachableThrough(parent, scope);
    }

    /**
     * Finds the row with the given id when it is in scope.
     *
     * <p>
     * A row outside the scope is reported exactly as an absent id is, so a
     * caller cannot tell a row they may not reach from one that does not
     * exist.
     * </p>
     *
     * {@snippet :
     *
     * Optional<NoteEntity> note = ownedRows.findById(id, scope);
     * }
     *
     * @param  id    the row's id.
     * @param  scope the rows the subject may reach.
     * @return       the row, or empty when it is absent or out of scope.
     */
    public Optional<E> findById(final Object id, final OwnershipScope scope) {

        return operations.findOne(byId(id, scope), entityType);
    }

    /**
     * Returns whether the row with the given id exists in scope.
     *
     * <p>
     * Passed the writable scope, this is the gate a change or a removal by id
     * checks first: the statement that follows addresses the row by id alone,
     * and without the gate it would reach a row the subject may only read,
     * or not at all.
     * </p>
     *
     * {@snippet :
     *
     * if (!ownedRows.existsById(id, scope.writable())) {
     *
     *     throw new NotFoundException(Note.class, id);
     * }
     * }
     *
     * @param  id    the row's id.
     * @param  scope the rows the subject may reach.
     * @return       {@code true} when the row exists and is in scope.
     */
    public boolean existsById(final Object id, final OwnershipScope scope) {

        return operations.exists(byId(id, scope), entityType);
    }

    /**
     * Locks the row with the given id when it is in scope, until the caller's transaction ends.
     *
     * <p>
     * The write that follows then changes a row the scope still covers: the database decides in the locking
     * read ({@code SELECT … FOR UPDATE}) — a row that changes owner in between is either locked first, and
     * waits for this write, or no longer matches. Checking with {@link #existsById(Object, OwnershipScope)}
     * and then writing by id would leave that window open. A row outside the scope is reported exactly as
     * an absent id is.
     * </p>
     *
     * {@snippet :
     *
     * if (!ownedRows.lock(id, ownership.writableScope())) {
     *
     *     throw new NotFoundException(Note.class, id);
     * }
     * template.update(entity);
     * }
     *
     * @param  id    the row's id.
     * @param  scope the rows the subject may change.
     * @return       whether a row in scope was locked.
     */
    public boolean lock(final Object id, final OwnershipScope scope) {

        final RelationalPersistentEntity<?> mapped
            = operations.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);
        final JdbcFilterSql inScope
            = tenancy.restrict(restrict(JdbcFilterSql.render(mapped, FilterRequest.empty()), mapped, scope), mapped);

        return JdbcRowLock.lock(jdbc, mapped, id, null, inScope);
    }

    /**
     * Removes every row the owner owns, through the aggregate operations so the
     * aggregate's own references go with each root.
     *
     * <p>
     * Joins the surrounding transaction and opens none.
     * </p>
     *
     * <p>
     * Aggregates are removed one at a time, and the database checks each removal as it runs, so rows
     * referencing each other (a category and its parent) cannot go in an arbitrary order. The properties
     * naming the entity's own type are set to {@code null} on the owner's rows first, in one statement.
     * </p>
     *
     * {@snippet :
     *
     * long removed = ownedRows.eraseOwnedBy("alice");
     *
     * long categories = categoryRows.eraseOwnedBy("alice", "parent");
     * }
     *
     * @param  owner          the owner value the rows carry.
     * @param  selfReferences the entity's properties referencing its own type, detached before the rows go.
     * @return                how many rows were removed.
     */
    public long eraseOwnedBy(final Object owner, final String... selfReferences) {

        Objects.requireNonNull(owner, OWNER_ARG);

        for (final String property: selfReferences) {

            detach(owner, property);
        }
        final Query ownedByOwner = Query.query(restriction(OwnershipScope.ownedOnly(owner)));
        final List<E> rows = operations.findAll(ownedByOwner, entityType);

        operations.deleteAll(rows);

        return rows.size();
    }

    /**
     * Reads the ids of the rows the owner owns, so work that hangs off them, such as stored files, can be
     * removed before the rows go.
     *
     * {@snippet :
     *
     * List<UUID> ids = ownedRows.ownedIds("alice", UUID.class);
     * }
     *
     * @param  <K>    the id type.
     * @param  owner  the owner value the rows carry.
     * @param  idType the id's Java type.
     * @return        the ids of the owner's rows.
     */
    public <K> List<K> ownedIds(final Object owner, final Class<K> idType) {

        Objects.requireNonNull(owner, OWNER_ARG);
        Objects.requireNonNull(idType, "idType");
        final RelationalPersistentEntity<?> mapped
            = operations.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);
        final Query ownedByOwner = Query.query(restriction(OwnershipScope.ownedOnly(owner)));

        return operations.findAll(ownedByOwner, entityType)
            .stream()
            .map(row -> idType.cast(mapped.getIdentifierAccessor(row).getRequiredIdentifier()))
            .toList();
    }

    private void detach(final Object owner, final String property) {

        final RelationalPersistentEntity<?> mapped
            = operations.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);
        final JdbcFilterSql ownedByOwner = tenancy.restrict(JdbcFilterSql.render(mapped, FilterRequest.empty())
            .ownedBy(mapped, OwnershipScope.ownedOnly(owner), ownerColumnProperty, ""), mapped);
        final String column
            = SqlIdentifiers.quoted(mapped.getRequiredPersistentProperty(property).getColumnName().getReference());
        final String sql = "UPDATE "
            + SqlIdentifiers.quoted(mapped.getTableName().getReference())
            + " SET "
            + column
            + " = NULL WHERE "
            + column
            + " IS NOT NULL AND ("
            + ownedByOwner.whereClause()
            + ')';

        jdbc.update(sql, ownedByOwner.parameters());
    }

    private Query byId(final Object id, final OwnershipScope scope) {

        final Criteria byId = Criteria.where(ID_PROPERTY).is(id);
        return Query.query(RelationalConjunction.conjoin(byId, restriction(scope)));
    }

    // Spring Data's criteria carry no sub-select, so the parents the scope reaches are resolved first and the
    // entity is narrowed to the rows pointing at them. A scope reaching no parent matches no row.
    private Criteria reachableThrough(final Parent owning, final OwnershipScope scope) {

        final RelationalPersistentEntity<?> mapped = mappedParent(owning);
        final Query parents = Query.query(RelationalOwnershipCriteria.scoped(scope, owning.ownerProperty(),
            owning.publishedProperty(), owning.partyProperty()));
        final List<Object> ids = new ArrayList<>();

        for (final Object row: operations.findAll(parents, owning.type())) {

            ids.add(mapped.getIdentifierAccessor(row).getRequiredIdentifier());
        }

        if (scope.matchesNothing() || ids.isEmpty()) {

            return Criteria.where(owning.foreignKeyProperty()).isNull().and(owning.foreignKeyProperty()).isNotNull();
        }

        return Criteria.where(owning.foreignKeyProperty()).in(ids);
    }

    private RelationalPersistentEntity<?> mappedParent(final Parent owning) {

        return operations.getConverter().getMappingContext().getRequiredPersistentEntity(owning.type());
    }

    /**
     * The mapped properties a directly owned entity narrows by, all empty for one owned through a parent.
     *
     * @param owner     the mapped property holding a row's owner.
     * @param published the mapped property holding the published flag, empty when rows cannot be published.
     * @param party     the mapped property holding the second subject, empty when the entity has none.
     */
    private record Columns(String owner, String published, String party) {}

    /**
     * The parent an entity is owned through.
     *
     * @param type               the parent's mapped entity class.
     * @param foreignKeyProperty the entity's mapped property pointing at the parent.
     * @param ownerProperty      the parent's mapped property holding its owner.
     * @param publishedProperty  the parent's mapped property holding its published flag, empty when its rows
     *                           cannot be published.
     * @param partyProperty      the parent's mapped property holding its second subject, empty when it has none.
     */
    private record Parent(
        Class<?> type, String foreignKeyProperty, String ownerProperty, String publishedProperty,
        String partyProperty) {}
}
