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

import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.r2dbc.core.ReactiveSelectOperation.ReactiveSelect;
import org.springframework.data.r2dbc.core.ReactiveSelectOperation.SelectWithProjection;
import org.springframework.data.r2dbc.core.ReactiveSelectOperation.SelectWithQuery;
import org.springframework.data.r2dbc.core.ReactiveSelectOperation.TerminatingSelect;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.sql.SqlIdentifier;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * The fluent select of {@link TenantConfinedR2dbcOperations}: it collects the table, the projection and the query,
 * and builds the real select only when a terminal operation is subscribed, so the query it runs carries the tenant of
 * the subscribing pipeline.
 *
 * {@snippet :
 *
 * Flux<TicketEntity> mine = confined.select(TicketEntity.class).matching(query).all();
 * }
 *
 * @param  <T> the type each row is read as.
 * @author     Malcolm Rozé
 * @see        TenantConfinedR2dbcOperations
 * @since      0.9.0
 */
final class ConfinedSelect<T> implements ReactiveSelect<T> {

    /** Narrows the query to the tenant. */
    private final TenantConfinedR2dbcOperations confinement;

    /** The unconfined operations the real select is built on. */
    private final R2dbcEntityOperations delegate;

    /** The entity the select addresses. */
    private final Class<?> domainType;

    /** The type each row is read as. */
    private final Class<T> returnType;

    /** The table the select reads, {@code null} for the entity's own. */
    private final @Nullable SqlIdentifier table;

    /** The fetch size, {@code null} for the driver's. */
    private final @Nullable Integer fetchSize;

    /** The query before it is narrowed. */
    private final Query query;

    ConfinedSelect(
        final TenantConfinedR2dbcOperations confined, final R2dbcEntityOperations operations,
        final Class<T> entityType) {

        this(confined, operations, entityType, entityType, null, null, Query.empty());
    }

    private ConfinedSelect(
        final TenantConfinedR2dbcOperations confined, final R2dbcEntityOperations operations, final Class<?> entityType,
        final Class<T> resultType, final @Nullable SqlIdentifier tableName, final @Nullable Integer size,
        final Query selection) {

        this.confinement = confined;
        this.delegate = operations;
        this.domainType = entityType;
        this.returnType = resultType;
        this.table = tableName;
        this.fetchSize = size;
        this.query = selection;
    }

    @Override
    public SelectWithProjection<T> from(final SqlIdentifier tableName) {

        return new ConfinedSelect<>(confinement, delegate, domainType, returnType, tableName, fetchSize, query);
    }

    @Override
    public <R> SelectWithQuery<R> as(final Class<R> resultType) {

        return new ConfinedSelect<>(confinement, delegate, domainType, resultType, table, fetchSize, query);
    }

    @Override
    public SelectWithQuery<T> withFetchSize(final int size) {

        return new ConfinedSelect<>(confinement, delegate, domainType, returnType, table, size, query);
    }

    @Override
    public TerminatingSelect<T> matching(final Query selection) {

        return new ConfinedSelect<>(confinement, delegate, domainType, returnType, table, fetchSize, selection);
    }

    @Override
    public Mono<Long> count() {

        return Mono.defer(() -> confinement.confined(domainType, query).flatMap(narrowed -> real(narrowed).count()));
    }

    @Override
    public Mono<Boolean> exists() {

        return Mono.defer(() -> confinement.confined(domainType, query).flatMap(narrowed -> real(narrowed).exists()));
    }

    @Override
    public Mono<T> first() {

        return oneOf(TerminatingSelect::first);
    }

    @Override
    public Mono<T> one() {

        return oneOf(TerminatingSelect::one);
    }

    @Override
    public Flux<T> all() {

        return Flux.defer(() -> confinement.confined(domainType, query).flatMapMany(narrowed -> real(narrowed).all()));
    }

    private Mono<T> oneOf(final Function<TerminatingSelect<T>, Mono<T>> terminal) {

        return Mono
            .defer(() -> confinement.confined(domainType, query).flatMap(narrowed -> terminal.apply(real(narrowed))));
    }

    // The select Spring Data builds for the narrowed query: the same table, projection and fetch size the caller
    // asked for, the only difference being the tenant predicate.
    @SuppressWarnings("unchecked")
    private TerminatingSelect<T> real(final Query narrowed) {

        final ReactiveSelect<Object> base = delegate.select((Class<Object>) domainType);
        final SelectWithProjection<Object> sourced;

        if (table == null) {

            sourced = base;
        } else {

            sourced = base.from(table);
        }
        SelectWithQuery<T> projected = sourced.as(returnType);

        if (fetchSize != null) {

            projected = projected.withFetchSize(fetchSize);
        }
        return projected.matching(narrowed);
    }
}
