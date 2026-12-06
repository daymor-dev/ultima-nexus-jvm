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
import java.util.Optional;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.springframework.dao.IncorrectUpdateSemanticsDataAccessException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jdbc.core.JdbcAggregateOperations;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.data.jdbc.core.convert.JdbcConverter;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.CriteriaDefinition;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.sql.SqlIdentifier;
import org.springframework.data.support.PageableExecutionUtils;
import org.springframework.jdbc.core.RowMapper;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;

/**
 * Aggregate operations confining every statement on a tenant-scoped entity to the current tenant.
 *
 * <p>
 * Built by {@link JdbcTenancy#confine(JdbcAggregateOperations)}. An entity carrying no {@link JdbcTenantColumn}
 * property passes straight through. For a marked one:
 * </p>
 * <ul>
 * <li>every read — by id, by ids, by query, page, stream, count, existence — carries the tenant criteria, so a
 * row of another tenant is answered exactly as an absent one;</li>
 * <li>an insert writes the current tenant into the row, whatever the row carried;</li>
 * <li>an update or a delete of a row the current tenant does not hold changes nothing: an update fails as an
 * update of a missing row does, a delete is a no-op. The tenant column is insert-only, so a row never moves to
 * another tenant between the check and the write;</li>
 * <li>an upsert inserts unless the current tenant holds the row, so it never overwrites another tenant's.</li>
 * </ul>
 *
 * <p>
 * The converter, the data-access strategy and the row mapper are handed out unchanged: they issue no statement
 * of their own a caller could aim at a tenant's rows without a query passing through here.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    JdbcTenancy
 * @since  0.9.0
 */
// JdbcAggregateOperations declares 31 methods, and every one must be confined or delegated: the size and the
// coupling are the interface's, not a design that could be split.
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CouplingBetweenObjects", "checkstyle:MethodCount"
})
final class TenantConfinedJdbcOperations implements JdbcAggregateOperations {

    /** The property every mapped aggregate's identifier is exposed under. */
    private static final String ID_PROPERTY = "id";

    /** The operations every statement is delegated to. */
    private final JdbcAggregateOperations delegate;

    /** The tenancy supplying the current tenant. */
    private final JdbcTenancy tenancy;

    TenantConfinedJdbcOperations(final JdbcAggregateOperations operations, final JdbcTenancy confinement) {

        this.delegate = operations;
        this.tenancy = confinement;
    }

    @Override
    public <T> T save(final T instance) {

        if (!scoped(instance.getClass())) {

            return delegate.save(instance);
        }

        if (mapped(instance.getClass()).isNew(instance)) {

            return insert(instance);
        }
        return update(instance);
    }

    @Override
    public <T> List<T> saveAll(final Iterable<T> instances) {

        final List<T> saved = new ArrayList<>();

        for (final T instance: instances) {

            saved.add(save(instance));
        }
        return List.copyOf(saved);
    }

    @Override
    public <T> T insert(final T instance) {

        return delegate.insert(tenancy.stamp(delegate, instance));
    }

    @Override
    public <T> Iterable<T> insertAll(final Iterable<T> instances) {

        final List<T> stamped = new ArrayList<>();

        for (final T instance: instances) {

            stamped.add(tenancy.stamp(delegate, instance));
        }
        return delegate.insertAll(stamped);
    }

    @Override
    public <T> T update(final T instance) {

        requireHeld(instance);

        return delegate.update(instance);
    }

    @Override
    public <T> List<T> updateAll(final Iterable<T> instances) {

        for (final T instance: instances) {

            requireHeld(instance);
        }
        return delegate.updateAll(instances);
    }

    @Override
    public <T> T upsert(final T instance) {

        if (!scoped(instance.getClass())) {

            return delegate.upsert(instance);
        }

        if (held(instance)) {

            return delegate.update(instance);
        }
        return insert(instance);
    }

    @Override
    public long count(final Class<?> domainType) {

        if (!scoped(domainType)) {

            return delegate.count(domainType);
        }
        return delegate.count(Query.query(tenantOf(domainType)), domainType);
    }

    @Override
    public <T> long count(final Query query, final Class<T> domainType) {

        return delegate.count(confined(query, domainType), domainType);
    }

    @Override
    public <T> boolean exists(final Query query, final Class<T> domainType) {

        return delegate.exists(confined(query, domainType), domainType);
    }

    @Override
    public <T> boolean existsById(final Object id, final Class<T> domainType) {

        if (!scoped(domainType)) {

            return delegate.existsById(id, domainType);
        }
        return delegate.exists(byId(id, domainType), domainType);
    }

    @Override
    public <T> @Nullable T findById(final Object id, final Class<T> domainType) {

        if (!scoped(domainType)) {

            return delegate.findById(id, domainType);
        }
        return delegate.findOne(byId(id, domainType), domainType).orElse(null);
    }

    @Override
    public <T> List<T> findAllById(final Iterable<?> ids, final Class<T> domainType) {

        if (!scoped(domainType)) {

            return delegate.findAllById(ids, domainType);
        }
        return delegate.findAll(byIds(ids, domainType), domainType);
    }

    @Override
    public <T> Stream<T> streamAllByIds(final Iterable<?> ids, final Class<T> domainType) {

        if (!scoped(domainType)) {

            return delegate.streamAllByIds(ids, domainType);
        }
        return delegate.streamAll(byIds(ids, domainType), domainType);
    }

    @Override
    public <T> List<T> findAll(final Class<T> domainType) {

        if (!scoped(domainType)) {

            return delegate.findAll(domainType);
        }
        return delegate.findAll(Query.query(tenantOf(domainType)), domainType);
    }

    @Override
    public <T> List<T> findAll(final Class<T> domainType, final Sort sort) {

        if (!scoped(domainType)) {

            return delegate.findAll(domainType, sort);
        }
        return delegate.findAll(Query.query(tenantOf(domainType)).sort(sort), domainType);
    }

    // The interface still declares the paged reads, deprecated for removal: an implementation must override them,
    // and every override is a use the compiler reports. They are confined like every other read.
    @Override
    @Deprecated(forRemoval = true)
    @SuppressWarnings("removal")
    public <T> Page<T> findAll(final Class<T> domainType, final Pageable pageable) {

        return findAll(Query.empty(), domainType, pageable);
    }

    @Override
    public <T> List<T> findAll(final Query query, final Class<T> domainType) {

        return delegate.findAll(confined(query, domainType), domainType);
    }

    // The interface still declares the paged reads, deprecated for removal: an implementation must override them,
    // and every override is a use the compiler reports. They are confined like every other read.
    @Override
    @Deprecated(forRemoval = true)
    @SuppressWarnings("removal")
    public <T> Page<T> findAll(final Query query, final Class<T> domainType, final Pageable pageable) {

        final Query confined = confined(query, domainType);
        final List<T> content = delegate.findAll(confined.with(pageable), domainType);

        return PageableExecutionUtils.getPage(content, pageable, () -> delegate.count(confined, domainType));
    }

    @Override
    public <T> Stream<T> streamAll(final Class<T> domainType) {

        if (!scoped(domainType)) {

            return delegate.streamAll(domainType);
        }
        return delegate.streamAll(Query.query(tenantOf(domainType)), domainType);
    }

    @Override
    public <T> Stream<T> streamAll(final Class<T> domainType, final Sort sort) {

        if (!scoped(domainType)) {

            return delegate.streamAll(domainType, sort);
        }
        return delegate.streamAll(Query.query(tenantOf(domainType)).sort(sort), domainType);
    }

    @Override
    public <T> Stream<T> streamAll(final Query query, final Class<T> domainType) {

        return delegate.streamAll(confined(query, domainType), domainType);
    }

    @Override
    public <T> Optional<T> findOne(final Query query, final Class<T> domainType) {

        return delegate.findOne(confined(query, domainType), domainType);
    }

    @Override
    public <T> void deleteById(final Object id, final Class<T> domainType) {

        if (!scoped(domainType) || delegate.exists(byId(id, domainType), domainType)) {

            delegate.deleteById(id, domainType);
        }
    }

    @Override
    public <T> void deleteAllById(final Iterable<?> ids, final Class<T> domainType) {

        if (!scoped(domainType)) {

            delegate.deleteAllById(ids, domainType);
            return;
        }
        final RelationalPersistentEntity<?> mapped = mapped(domainType);
        final List<Object> held = new ArrayList<>();

        for (final T row: delegate.findAll(byIds(ids, domainType), domainType)) {

            held.add(mapped.getIdentifierAccessor(row).getRequiredIdentifier());
        }

        if (!held.isEmpty()) {

            delegate.deleteAllById(held, domainType);
        }
    }

    @Override
    public <T> void delete(final T instance) {

        if (!scoped(instance.getClass()) || held(instance)) {

            delegate.delete(instance);
        }
    }

    @Override
    public void deleteAll(final Class<?> domainType) {

        if (!scoped(domainType)) {

            delegate.deleteAll(domainType);
            return;
        }
        delegate.deleteAll(delegate.findAll(Query.query(tenantOf(domainType)), domainType));
    }

    @Override
    public <T> void deleteAll(final Iterable<? extends T> instances) {

        final List<T> held = new ArrayList<>();

        for (final T instance: instances) {

            if (!scoped(instance.getClass()) || held(instance)) {

                held.add(instance);
            }
        }

        if (!held.isEmpty()) {

            delegate.deleteAll(held);
        }
    }

    @Override
    public JdbcConverter getConverter() {

        return delegate.getConverter();
    }

    @Override
    public DataAccessStrategy getDataAccessStrategy() {

        return delegate.getDataAccessStrategy();
    }

    @Override
    public <T> RowMapper<? extends T> getRowMapper(final Class<T> domainType) {

        return delegate.getRowMapper(domainType);
    }

    private <T> void requireHeld(final T instance) {

        if (scoped(instance.getClass()) && !held(instance)) {

            throw new IncorrectUpdateSemanticsDataAccessException(
                "No " + instance.getClass().getSimpleName() + " row with this id belongs to the current tenant");
        }
    }

    private boolean held(final Object instance) {

        final Class<?> type = instance.getClass();
        final Object id = mapped(type).getIdentifierAccessor(instance).getIdentifier();

        return id != null && delegate.exists(byId(id, type), type);
    }

    private Query confined(final Query query, final Class<?> domainType) {

        if (!scoped(domainType)) {

            return query;
        }
        final Criteria requested
            = query.getCriteria().map(TenantConfinedJdbcOperations::asCriteria).orElseGet(Criteria::empty);
        Query confined = Query.query(RelationalConjunction.conjoin(requested, tenantOf(domainType)))
            .columns(query.getColumns().toArray(SqlIdentifier[]::new))
            .sort(query.getSort());

        if (query.isLimited()) {

            confined = confined.limit(query.getLimit());
        }

        if (query.getOffset() >= 0) {

            confined = confined.offset(query.getOffset());
        }
        return confined;
    }

    private Query byId(final Object id, final Class<?> domainType) {

        return Query.query(RelationalConjunction.conjoin(Criteria.where(ID_PROPERTY).is(id), tenantOf(domainType)));
    }

    private Query byIds(final Iterable<?> ids, final Class<?> domainType) {

        final List<Object> values = new ArrayList<>();
        ids.forEach(values::add);

        return Query.query(RelationalConjunction.conjoin(Criteria.where(ID_PROPERTY).in(values), tenantOf(domainType)));
    }

    private Criteria tenantOf(final Class<?> domainType) {

        return tenancy.criteria(mapped(domainType));
    }

    private boolean scoped(final Class<?> domainType) {

        return tenancy.scoped(mapped(domainType));
    }

    private RelationalPersistentEntity<?> mapped(final Class<?> domainType) {

        return delegate.getConverter().getMappingContext().getRequiredPersistentEntity(domainType);
    }

    private static Criteria asCriteria(final CriteriaDefinition definition) {

        if (definition instanceof final Criteria criteria) {

            return criteria;
        }
        return Criteria.empty().and(definition);
    }
}
