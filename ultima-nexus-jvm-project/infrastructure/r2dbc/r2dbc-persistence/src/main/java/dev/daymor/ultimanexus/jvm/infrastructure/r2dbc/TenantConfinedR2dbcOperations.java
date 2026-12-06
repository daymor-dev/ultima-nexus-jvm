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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.Objects;

import org.springframework.data.mapping.PersistentPropertyAccessor;
import org.springframework.data.r2dbc.convert.R2dbcConverter;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.r2dbc.core.ReactiveDataAccessStrategy;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.data.relational.core.mapping.RelationalPersistentProperty;
import org.springframework.data.relational.core.query.Criteria;
import org.springframework.data.relational.core.query.CriteriaDefinition;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.query.Update;
import org.springframework.data.relational.core.sql.SqlIdentifier;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.relational.RelationalConjunction;

/**
 * The entity operations of a generated R2DBC adapter, with every statement on a tenant-scoped entity confined to the
 * tenant of the pipeline that subscribes it.
 *
 * <p>
 * Every way to read or write a row Spring Data R2DBC offers passes through here, the fluent {@code select},
 * {@code insert}, {@code update} and {@code delete} operations as well as the entity-taking ones, so no runtime
 * helper and no generated statement has a path around the tenant. The tenant is read when a statement is
 * subscribed, not when it is built ({@link R2dbcTenancy#tenant()}), and a statement run without a tenant fails with
 * {@code TenantRequiredException}:
 * </p>
 * <ul>
 * <li>a query gets the tenant predicate conjoined to its criteria, its sort, columns, limit and offset kept;</li>
 * <li>an insert writes the tenant into the row's tenant column, and nothing writes it again;</li>
 * <li>an entity update or delete first finds the row within the tenant: another tenant's row is completed empty,
 * exactly as an absent one;</li>
 * <li>an upsert and a statement given as a prepared operation are refused, because neither names the entity whose
 * tenant column they would have to state.</li>
 * </ul>
 * The raw {@code DatabaseClient} is handed out unconfined: a runtime helper that renders SQL itself states the tenant
 * through {@link R2dbcTenancy}, and is refused for a tenant-scoped entity when it was not given the tenancy.
 *
 * {@snippet :
 *
 * R2dbcEntityOperations confined = R2dbcTenancy.rowLevel(tenantContext).confine(template);
 * }
 *
 * @author Malcolm Rozé
 * @see    R2dbcTenancy
 * @since  0.9.0
 */
// The class implements the framework's whole entity-operations interface, each statement confined in turn: its size
// is the interface's, not a design that should be split.
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CouplingBetweenObjects"
})
final class TenantConfinedR2dbcOperations extends AbstractUnconfinableR2dbcOperations {

    /** The unconfined operations every confined statement runs through. */
    private final R2dbcEntityOperations delegate;

    /** The tenancy deciding the tenant and the entities it confines. */
    private final R2dbcTenancy tenancy;

    TenantConfinedR2dbcOperations(final R2dbcEntityOperations operations, final R2dbcTenancy confinement) {

        super();
        this.delegate = Objects.requireNonNull(operations, "operations");
        this.tenancy = Objects.requireNonNull(confinement, "confinement");
    }

    /**
     * The tenancy confining these operations.
     *
     * @return the tenancy.
     */
    R2dbcTenancy confinement() {

        return tenancy;
    }

    /**
     * Returns the query narrowed to the pipeline's tenant.
     *
     * @param  type  the entity the query addresses.
     * @param  query the query to narrow.
     * @return       a publisher emitting the narrowed query, failing without a tenant when the entity is confined.
     */
    Mono<Query> confined(final Class<?> type, final Query query) {

        return tenancy.criteria(mapped(type)).map(tenant -> narrowed(query, tenant));
    }

    private RelationalPersistentEntity<?> mapped(final Class<?> type) {

        return delegate.getConverter().getMappingContext().getRequiredPersistentEntity(type);
    }

    private static Query narrowed(final Query query, final Criteria tenant) {

        if (tenant.isEmpty()) {

            return query;
        }
        final Criteria requested = criteriaOf(query);
        Query narrowed = Query.query(RelationalConjunction.conjoin(requested, tenant));

        if (!query.getColumns().isEmpty()) {

            narrowed = narrowed.columns(query.getColumns().toArray(SqlIdentifier[]::new));
        }

        if (query.isSorted()) {

            narrowed = narrowed.sort(query.getSort());
        }

        if (query.isLimited()) {

            narrowed = narrowed.limit(query.getLimit());
        }

        if (query.getOffset() > 0) {

            narrowed = narrowed.offset(query.getOffset());
        }
        return narrowed;
    }

    // A query built by the framework or by Spring Data carries a Criteria; any other definition cannot be conjoined
    // with the tenant without losing it, so it is refused instead of run unconfined.
    private static Criteria criteriaOf(final Query query) {

        final CriteriaDefinition definition = query.getCriteria().orElse(Criteria.empty());

        if (definition instanceof final Criteria criteria) {

            return criteria;
        }
        throw new IllegalArgumentException(
            "A tenant-scoped query must carry a Spring Data Criteria, not " + definition.getClass().getName());
    }

    // The tenant is written into the row about to be inserted, from the pipeline alone: never from the row a caller
    // hands in, so a body naming another tenant cannot move a row.
    private <T> Mono<T> stamped(final T entity) {

        final RelationalPersistentEntity<?> mapped = mapped(entity.getClass());

        if (!tenancy.stamps(mapped)) {

            return tenancy.criteria(mapped).thenReturn(entity);
        }
        return tenancy.tenant().map(tenant -> {

            write(mapped, entity, tenant);
            return entity;
        });
    }

    private <S> void write(final RelationalPersistentEntity<S> mapped, final Object entity, final String tenant) {

        final RelationalPersistentProperty column = Objects.requireNonNull(tenancy.column(mapped), "column");
        final S row = mapped.getType().cast(entity);
        final PersistentPropertyAccessor<S> accessor = mapped.getPropertyAccessor(row);
        accessor.setProperty(column, tenant);

        // An immutable row is copied by the accessor, never changed: reading the row itself back shows it unstamped.
        if (!tenant.equals(mapped.getPropertyAccessor(row).getProperty(column))) {

            throw new IllegalStateException(mapped.getType().getSimpleName()
                + " is tenant-scoped and immutable: its tenant cannot be written into the row being inserted");
        }
    }

    // The row an entity write addresses, by its identifier, within the tenant: its tenant never changes, so what is
    // found now is what the write reaches.
    private Mono<Boolean> held(final Object entity) {

        final RelationalPersistentEntity<?> mapped = mapped(entity.getClass());
        final Object id = mapped.getIdentifierAccessor(entity).getRequiredIdentifier();
        final Query byId = Query.query(Criteria.where(mapped.getRequiredIdProperty().getName()).is(id));

        return confined(entity.getClass(), byId).flatMap(query -> delegate.exists(query, entity.getClass()));
    }

    @Override
    public DatabaseClient getDatabaseClient() {

        return delegate.getDatabaseClient();
    }

    @Override
    @Deprecated
    @SuppressWarnings("deprecation")
    public ReactiveDataAccessStrategy getDataAccessStrategy() {

        return delegate.getDataAccessStrategy();
    }

    @Override
    public R2dbcConverter getConverter() {

        return delegate.getConverter();
    }

    @Override
    public Mono<Long> count(final Query query, final Class<?> entityClass) {

        return confined(entityClass, query).flatMap(confinedQuery -> delegate.count(confinedQuery, entityClass));
    }

    @Override
    public Mono<Boolean> exists(final Query query, final Class<?> entityClass) {

        return confined(entityClass, query).flatMap(confinedQuery -> delegate.exists(confinedQuery, entityClass));
    }

    @Override
    public <T> Flux<T> select(final Query query, final Class<T> entityClass) {

        return confined(entityClass, query).flatMapMany(confinedQuery -> delegate.select(confinedQuery, entityClass));
    }

    @Override
    public <T> ReactiveSelect<T> select(final Class<T> domainType) {

        return new ConfinedSelect<>(this, delegate, domainType);
    }

    @Override
    public <T> Mono<T> selectOne(final Query query, final Class<T> entityClass) {

        return confined(entityClass, query).flatMap(confinedQuery -> delegate.selectOne(confinedQuery, entityClass));
    }

    @Override
    public <T> Mono<T> insert(final T entity) {

        return stamped(entity).flatMap(delegate::insert);
    }

    @Override
    public <T> ReactiveInsert<T> insert(final Class<T> domainType) {

        return new ConfinedInsert<>(this, delegate.insert(domainType));
    }

    @Override
    public Mono<Long> update(final Query query, final Update update, final Class<?> entityClass) {

        return confined(entityClass, query)
            .flatMap(confinedQuery -> delegate.update(confinedQuery, update, entityClass));
    }

    @Override
    public <T> Mono<T> update(final T entity) {

        return held(entity).filter(Boolean::booleanValue).flatMap(found -> delegate.update(entity));
    }

    @Override
    public ReactiveUpdate update(final Class<?> domainType) {

        return new ConfinedUpdate(this, delegate, domainType);
    }

    @Override
    public Mono<Long> delete(final Query query, final Class<?> entityClass) {

        return confined(entityClass, query).flatMap(confinedQuery -> delegate.delete(confinedQuery, entityClass));
    }

    @Override
    public <T> Mono<T> delete(final T entity) {

        return held(entity).filter(Boolean::booleanValue).flatMap(found -> delegate.delete(entity));
    }

    @Override
    public ReactiveDelete delete(final Class<?> domainType) {

        return new ConfinedDelete(this, delegate, domainType);
    }

    /**
     * Stamps the tenant of the pipeline into a row about to be inserted.
     *
     * @param  <T>    the entity type.
     * @param  entity the row.
     * @return        a publisher emitting the same row, now carrying the tenant.
     */
    <T> Mono<T> stamp(final T entity) {

        return stamped(entity);
    }
}
