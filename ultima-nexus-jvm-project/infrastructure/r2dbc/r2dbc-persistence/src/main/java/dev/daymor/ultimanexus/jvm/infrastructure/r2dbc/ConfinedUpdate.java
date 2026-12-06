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

import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.r2dbc.core.ReactiveUpdateOperation.ReactiveUpdate;
import org.springframework.data.r2dbc.core.ReactiveUpdateOperation.TerminatingUpdate;
import org.springframework.data.r2dbc.core.ReactiveUpdateOperation.UpdateWithQuery;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.query.Update;
import org.springframework.data.relational.core.sql.SqlIdentifier;
import reactor.core.publisher.Mono;

/**
 * The fluent update of {@link TenantConfinedR2dbcOperations}: the query it matches is narrowed to the tenant of the
 * subscribing pipeline when the update is applied, so it can never reach another tenant's rows.
 *
 * {@snippet :
 *
 * Mono<Long> changed = confined.update(TicketEntity.class).matching(query).apply(update);
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantConfinedR2dbcOperations
 * @since  0.9.0
 */
final class ConfinedUpdate implements ReactiveUpdate {

    /** Narrows the query to the tenant. */
    private final TenantConfinedR2dbcOperations confinement;

    /** The unconfined operations the real update is built on. */
    private final R2dbcEntityOperations delegate;

    /** The entity the update addresses. */
    private final Class<?> domainType;

    /** The table updated, {@code null} for the entity's own. */
    private final @Nullable SqlIdentifier table;

    /** The query before it is narrowed. */
    private final Query query;

    ConfinedUpdate(
        final TenantConfinedR2dbcOperations confined, final R2dbcEntityOperations operations,
        final Class<?> entityType) {

        this(confined, operations, entityType, null, Query.empty());
    }

    private ConfinedUpdate(
        final TenantConfinedR2dbcOperations confined, final R2dbcEntityOperations operations, final Class<?> entityType,
        final @Nullable SqlIdentifier tableName, final Query selection) {

        this.confinement = confined;
        this.delegate = operations;
        this.domainType = entityType;
        this.table = tableName;
        this.query = selection;
    }

    @Override
    public UpdateWithQuery inTable(final SqlIdentifier tableName) {

        return new ConfinedUpdate(confinement, delegate, domainType, tableName, query);
    }

    @Override
    public TerminatingUpdate matching(final Query selection) {

        return new ConfinedUpdate(confinement, delegate, domainType, table, selection);
    }

    @Override
    public Mono<Long> apply(final Update update) {

        return Mono.defer(() -> confinement.confined(domainType, query).flatMap(narrowed -> real(narrowed, update)));
    }

    private Mono<Long> real(final Query narrowed, final Update update) {

        final ReactiveUpdate base = delegate.update(domainType);

        if (table == null) {

            return base.matching(narrowed).apply(update);
        }
        return base.inTable(table).matching(narrowed).apply(update);
    }
}
