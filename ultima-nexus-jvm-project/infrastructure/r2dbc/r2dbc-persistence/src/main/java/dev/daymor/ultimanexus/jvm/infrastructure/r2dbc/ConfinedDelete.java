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
import org.springframework.data.r2dbc.core.ReactiveDeleteOperation.DeleteWithQuery;
import org.springframework.data.r2dbc.core.ReactiveDeleteOperation.ReactiveDelete;
import org.springframework.data.r2dbc.core.ReactiveDeleteOperation.TerminatingDelete;
import org.springframework.data.relational.core.query.Query;
import org.springframework.data.relational.core.sql.SqlIdentifier;
import reactor.core.publisher.Mono;

/**
 * The fluent delete of {@link TenantConfinedR2dbcOperations}: the query it matches is narrowed to the tenant of the
 * subscribing pipeline when the delete runs, so it can never remove another tenant's rows.
 *
 * {@snippet :
 *
 * Mono<Long> removed = confined.delete(TicketEntity.class).matching(query).all();
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantConfinedR2dbcOperations
 * @since  0.9.0
 */
final class ConfinedDelete implements ReactiveDelete {

    /** Narrows the query to the tenant. */
    private final TenantConfinedR2dbcOperations confinement;

    /** The unconfined operations the real delete is built on. */
    private final R2dbcEntityOperations delegate;

    /** The entity the delete addresses. */
    private final Class<?> domainType;

    /** The table deleted from, {@code null} for the entity's own. */
    private final @Nullable SqlIdentifier table;

    /** The query before it is narrowed. */
    private final Query query;

    ConfinedDelete(
        final TenantConfinedR2dbcOperations confined, final R2dbcEntityOperations operations,
        final Class<?> entityType) {

        this(confined, operations, entityType, null, Query.empty());
    }

    private ConfinedDelete(
        final TenantConfinedR2dbcOperations confined, final R2dbcEntityOperations operations, final Class<?> entityType,
        final @Nullable SqlIdentifier tableName, final Query selection) {

        this.confinement = confined;
        this.delegate = operations;
        this.domainType = entityType;
        this.table = tableName;
        this.query = selection;
    }

    @Override
    public DeleteWithQuery from(final SqlIdentifier tableName) {

        return new ConfinedDelete(confinement, delegate, domainType, tableName, query);
    }

    @Override
    public TerminatingDelete matching(final Query selection) {

        return new ConfinedDelete(confinement, delegate, domainType, table, selection);
    }

    @Override
    public Mono<Long> all() {

        return Mono.defer(() -> confinement.confined(domainType, query).flatMap(this::real));
    }

    private Mono<Long> real(final Query narrowed) {

        final ReactiveDelete base = delegate.delete(domainType);

        if (table == null) {

            return base.matching(narrowed).all();
        }
        return base.from(table).matching(narrowed).all();
    }
}
