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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcOperations;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.SqlIdentifiers;

/**
 * Soft-deletes, restores and lists the trash of one Spring Data JDBC table
 * through a mapped {@code deleted} flag column.
 *
 * <p>
 * Spring Data JDBC offers no soft delete, so the framework maps the flag
 * itself: the generated entity declares a {@code boolean deleted} property that
 * is {@code @InsertOnlyProperty}, written {@code false} when the row is created
 * and never again by an entity write, so a stale replacement cannot silently
 * bring a deleted row back. This class is the only writer of the flag. Each
 * transition is one {@code UPDATE} whose {@code WHERE} clause carries the
 * flag's expected value, so the affected-row count is the existence check and
 * nothing can change the row between a check and the write.
 * </p>
 *
 * <p>
 * Reads hide the trash by being handed {@link #visible()} as the standing
 * criteria of the {@link JdbcQueryExecutor}; the by-id lookups of the adapter
 * go through {@link #findVisible(Object)} and {@link #existsVisible(Object)}.
 * </p>
 *
 * {@snippet :
 *
 * JdbcSoftDelete<NoteEntity> softDelete = new JdbcSoftDelete<>(template, jdbc, NoteEntity.class);
 *
 * boolean hidden = softDelete.markDeleted(id);
 *
 * boolean back = softDelete.restore(id);
 * }
 *
 * @param  <E> the mapped entity type whose rows are soft-deleted.
 * @author     Malcolm Rozé
 * @see        JdbcQueryExecutor
 * @since      0.9.0
 */
public final class JdbcSoftDelete<E> {

    /** The mapped property and column holding the flag. */
    public static final String DELETED = "deleted";

    /** The comparison of a column with a bound parameter. */
    private static final String EQUALS_PARAM = " = :";

    /** The bind name of the value the transition writes. */
    private static final String TARGET_PARAM = "targetState";

    /** The bind name of the value the row must hold for the transition to apply. */
    private static final String CURRENT_PARAM = "currentState";

    /** The bind name of the row's identifier. */
    private static final String ID_PARAM = "rowId";

    /** The SQL conjunction keyword. */
    private static final String AND = " AND ";

    /** The initial capacity of a rendered transition. */
    private static final int SQL_INITIAL_CAPACITY = 160;

    /** The blocking Spring Data JDBC entry point. */
    private final JdbcAggregateOperations operations;

    /** The named-parameter operations the transitions run through. */
    private final NamedParameterJdbcOperations jdbc;

    /** The mapped entity class. */
    private final Class<E> entityType;

    /** The tenancy confining a tenant-scoped entity's transitions and reads to the current tenant's rows. */
    private final JdbcTenancy tenancy;

    /**
     * Creates a helper bound to the template and mapped entity type.
     *
     * @param aggregateOperations the blocking Spring Data JDBC entry point.
     * @param jdbcOperations      the named-parameter operations.
     * @param entityClass         the mapped entity class, which declares the {@value #DELETED} property.
     */
    public JdbcSoftDelete(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Class<E> entityClass) {

        this(aggregateOperations, jdbcOperations, entityClass, JdbcTenancy.none());
    }

    private JdbcSoftDelete(
        final JdbcAggregateOperations aggregateOperations, final NamedParameterJdbcOperations jdbcOperations,
        final Class<E> entityClass, final JdbcTenancy confinement) {

        this.operations = confinement.confine(aggregateOperations);
        this.jdbc = jdbcOperations;
        this.entityType = entityClass;
        this.tenancy = confinement;
    }

    /**
     * Returns this helper confining a tenant-scoped entity's transitions and reads to the current tenant's rows.
     *
     * <p>
     * Without it the helper refuses to flag or restore a tenant-scoped row rather than reach one of any tenant.
     * </p>
     *
     * {@snippet :
     *
     * JdbcSoftDelete<NoteEntity> trash = new JdbcSoftDelete<>(template, jdbc, NoteEntity.class).confinedTo(tenancy);
     * }
     *
     * @param  confinement the tenancy of the entity.
     * @return             the confined helper.
     */
    public JdbcSoftDelete<E> confinedTo(final JdbcTenancy confinement) {

        return new JdbcSoftDelete<>(operations, jdbc, entityType, confinement);
    }

    /**
     * The criteria every ordinary read of a soft-deletable table must satisfy.
     *
     * @return {@code deleted = false}.
     */
    public static Criteria visible() {

        return Criteria.where(DELETED).isFalse();
    }

    /**
     * Hides the visible row with the identifier.
     *
     * @param  id the row's identifier.
     * @return    {@code true} when a visible row was hidden; {@code false} when none matched or it was deleted
     *            already.
     */
    public boolean markDeleted(final Object id) {

        return transition(id, false, true);
    }

    /**
     * Shows the soft-deleted row with the identifier again.
     *
     * @param  id the row's identifier.
     * @return    {@code true} when a hidden row became visible; {@code false} when none matched or it was not deleted.
     */
    public boolean restore(final Object id) {

        return transition(id, true, false);
    }

    /**
     * Finds the visible row with the identifier.
     *
     * @param  id the row's identifier.
     * @return    the row, or empty when it is absent or soft-deleted.
     */
    public Optional<E> findVisible(final Object id) {

        return operations.findOne(Query.query(byId(id).and(visible())), entityType);
    }

    /**
     * Whether a visible row has the identifier.
     *
     * @param  id the row's identifier.
     * @return    {@code true} when the row exists and is not soft-deleted.
     */
    public boolean existsVisible(final Object id) {

        return operations.exists(Query.query(byId(id).and(visible())), entityType);
    }

    /**
     * Finds the soft-deleted row with the identifier.
     *
     * @param  id the row's identifier.
     * @return    the row, or empty when it is absent or visible.
     */
    public Optional<E> findDeleted(final Object id) {

        return operations.findOne(Query.query(byId(id).and(hidden())), entityType);
    }

    /**
     * Lists the soft-deleted rows, in identifier order.
     *
     * @return the trash; empty when no row is soft-deleted.
     */
    public List<E> findDeleted() {

        final Sort byId = Sort.by(mappedEntity().getRequiredIdProperty().getName());

        return operations.findAll(Query.query(hidden()).sort(byId), entityType).stream().toList();
    }

    private boolean transition(final Object id, final boolean from, final boolean to) {

        final RelationalPersistentEntity<?> mapped = mappedEntity();
        final String flag
            = SqlIdentifiers.quoted(mapped.getRequiredPersistentProperty(DELETED).getColumnName().getReference());
        final String idColumn = SqlIdentifiers.quoted(mapped.getRequiredIdProperty().getColumnName().getReference());
        final JdbcFilterSql inTenant = tenancy.restrict(JdbcFilterSql.render(mapped, FilterRequest.empty()), mapped);
        final Map<String, @Nullable Object> parameters = new LinkedHashMap<>(inTenant.parameters());
        parameters.put(TARGET_PARAM, to);
        parameters.put(CURRENT_PARAM, from);
        parameters.put(ID_PARAM, id);
        final StringBuilder sql = new StringBuilder(SQL_INITIAL_CAPACITY).append("UPDATE ")
            .append(SqlIdentifiers.quoted(mapped.getTableName().getReference()))
            .append(" SET ")
            .append(flag)
            .append(EQUALS_PARAM)
            .append(TARGET_PARAM)
            .append(" WHERE ")
            .append(idColumn)
            .append(EQUALS_PARAM)
            .append(ID_PARAM)
            .append(AND)
            .append(flag)
            .append(EQUALS_PARAM)
            .append(CURRENT_PARAM);

        if (!inTenant.whereClause().isEmpty()) {

            sql.append(AND).append(inTenant.whereClause());
        }
        return jdbc.update(sql.toString(), parameters) > 0;
    }

    private Criteria byId(final Object id) {

        return Criteria.where(mappedEntity().getRequiredIdProperty().getName()).is(id);
    }

    private static Criteria hidden() {

        return Criteria.where(DELETED).isTrue();
    }

    private RelationalPersistentEntity<?> mappedEntity() {

        return operations.getConverter().getMappingContext().getRequiredPersistentEntity(entityType);
    }
}
