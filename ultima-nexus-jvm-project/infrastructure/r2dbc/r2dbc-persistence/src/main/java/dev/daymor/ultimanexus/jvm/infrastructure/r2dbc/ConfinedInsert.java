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

import org.springframework.data.r2dbc.core.ReactiveInsertOperation.ReactiveInsert;
import org.springframework.data.r2dbc.core.ReactiveInsertOperation.TerminatingInsert;
import org.springframework.data.relational.core.sql.SqlIdentifier;
import reactor.core.publisher.Mono;

/**
 * The fluent insert of {@link TenantConfinedR2dbcOperations}: the row is stamped with the tenant of the subscribing
 * pipeline before it is stored.
 *
 * {@snippet :
 *
 * Mono<TicketEntity> stored = confined.insert(TicketEntity.class).using(ticket);
 * }
 *
 * @param  <T> the type of the row stored.
 * @author     Malcolm Rozé
 * @see        TenantConfinedR2dbcOperations
 * @since      0.9.0
 */
final class ConfinedInsert<T> implements ReactiveInsert<T> {

    /** Stamps the tenant into the row. */
    private final TenantConfinedR2dbcOperations confinement;

    /** The unconfined insert the stamped row is stored by. */
    private final ReactiveInsert<T> delegate;

    ConfinedInsert(final TenantConfinedR2dbcOperations confined, final ReactiveInsert<T> insert) {

        this.confinement = confined;
        this.delegate = insert;
    }

    @Override
    public TerminatingInsert<T> into(final SqlIdentifier table) {

        return new Terminating<>(confinement, delegate.into(table));
    }

    @Override
    public Mono<T> using(final T object) {

        return new Terminating<>(confinement, delegate).using(object);
    }

    /**
     * The terminal step: stamps the row, then stores it.
     *
     * @param <T>         the type of the row stored.
     * @param confinement stamps the tenant into the row.
     * @param insert      the unconfined terminal insert the stamped row is stored by.
     */
    private record Terminating<T>(TenantConfinedR2dbcOperations confinement, TerminatingInsert<T> insert)
        implements TerminatingInsert<T> {

        @Override
        public Mono<T> using(final T object) {

            return confinement.stamp(object).flatMap(insert::using);
        }
    }
}
