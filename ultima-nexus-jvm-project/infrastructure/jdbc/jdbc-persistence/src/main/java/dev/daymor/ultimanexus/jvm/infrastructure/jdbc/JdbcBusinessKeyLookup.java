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

import java.util.Optional;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.Query;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalBusinessKey;
import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;

/**
 * Looks one row up by its business key, confined the way every other read of the entity is.
 *
 * <p>
 * The lookup translates the key into equality criteria on the key's properties, joins them to the owner restriction of
 * an owned entity and to the standing criteria of a soft-deleting one, so a row the caller may not read is reported
 * exactly as an absent key is. The operations it reads through are the adapter's own, which confine a tenant-scoped
 * table to the current tenant.
 * </p>
 *
 * {@snippet :
 *
 * JdbcBusinessKeyLookup<AccountEntity> lookup
 *     = new JdbcBusinessKeyLookup<>(template, AccountEntity.class, JdbcSoftDelete.visible(), "number");
 *
 * Optional<AccountEntity> account = lookup.find("ACC-1", restriction);
 * }
 *
 * @param  <E> the entity type.
 * @author     Malcolm Rozé
 * @see        JdbcQueryExecutor
 * @since      0.9.0
 */
public final class JdbcBusinessKeyLookup<E> {

    /** The operations the row is read through. */
    private final JdbcAggregateOperations operations;

    /** The entity type read. */
    private final Class<E> entityType;

    /** The criteria every row read must satisfy, empty for none. */
    private final Criteria standing;

    /** The entity's key properties, in declaration order. */
    private final String[] properties;

    /**
     * Creates the lookup.
     *
     * @param aggregateOperations the operations the row is read through, confined to the tenant when the table is.
     * @param entityClass         the entity type.
     * @param standingCriteria    the criteria every row read must satisfy, such as the visibility of a soft-deleting
     *                            entity; empty for none.
     * @param keyProperties       the entity's key properties, in declaration order.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The JdbcAggregateOperations is a Spring-managed singleton; storing the shared reference is "
            + "the intended wiring, not a representation exposure.")
    public JdbcBusinessKeyLookup(
        final JdbcAggregateOperations aggregateOperations, final Class<E> entityClass, final Criteria standingCriteria,
        final String... keyProperties) {

        this.operations = aggregateOperations;
        this.entityType = entityClass;
        this.standing = standingCriteria;
        this.properties = keyProperties.clone();
    }

    /**
     * Finds the row of the key.
     *
     * @param  businessKey the key: the value of the only property, or a map of every property's value.
     * @return             the row, or empty when none matches.
     */
    public Optional<E> find(final Object businessKey) {

        return find(businessKey, Criteria.empty());
    }

    /**
     * Finds the row of the key among the rows a restriction admits.
     *
     * @param  businessKey the key: the value of the only property, or a map of every property's value.
     * @param  restriction the owner scope of an owned entity.
     * @return             the row, or empty when none matches or the restriction excludes it.
     */
    public Optional<E> find(final Object businessKey, final Criteria restriction) {

        final Criteria key = RelationalBusinessKey.criteria(businessKey, properties);
        final Criteria narrowed = RelationalConjunction.conjoin(key, restriction);
        return operations.findOne(Query.query(RelationalConjunction.conjoin(narrowed, standing)), entityType);
    }
}
