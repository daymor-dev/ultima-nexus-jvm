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

import java.util.function.BiFunction;
import java.util.function.Function;

import io.r2dbc.spi.Row;
import io.r2dbc.spi.RowMetadata;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.r2dbc.core.ReactiveUpsertOperation;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.r2dbc.core.PreparedOperation;
import org.springframework.r2dbc.core.RowsFetchSpec;
import reactor.core.publisher.Mono;

/**
 * The statements of the entity operations a tenant-confined template refuses.
 *
 * <p>
 * A statement given as a prepared operation, a statement handed over as an execute spec and an upsert name no entity
 * whose tenant column could be stated, so running them would reach every tenant's rows. They are refused, never run
 * unconfined.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcEntityOperations confined = R2dbcTenancy.rowLevel(tenantContext).confine(template);
 * // confined.upsert(row) throws UnsupportedOperationException
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantConfinedR2dbcOperations
 * @since  0.9.0
 */
abstract class AbstractUnconfinableR2dbcOperations implements R2dbcEntityOperations {

    /** What a refused statement says. */
    private static final String UNCONFINABLE
        = "A statement given as a prepared operation or an upsert names no entity, "
            + "so its tenant column cannot be stated: use the entity operations of the confined template";

    @Override
    public <T> RowsFetchSpec<T> query(final PreparedOperation<?> operation, final Class<T> entityClass) {

        throw refused();
    }

    @Override
    public <T> RowsFetchSpec<T> query(
        final PreparedOperation<?> operation, final Class<?> entityClass, final Class<T> resultType) {

        throw refused();
    }

    @Override
    public <T> RowsFetchSpec<T> query(
        final PreparedOperation<?> operation, final BiFunction<Row, RowMetadata, T> rowMapper) {

        throw refused();
    }

    @Override
    public <T> RowsFetchSpec<T> query(
        final PreparedOperation<?> operation, final Class<?> entityClass,
        final BiFunction<Row, RowMetadata, T> rowMapper) {

        throw refused();
    }

    @Override
    public <T> RowsFetchSpec<T> query(final PreparedOperation<?> operation, final Function<Row, T> rowMapper) {

        throw refused();
    }

    @Override
    public <T> RowsFetchSpec<T> query(
        final PreparedOperation<?> operation, final Class<?> entityClass, final Function<Row, T> rowMapper) {

        throw refused();
    }

    @Override
    public <T> RowsFetchSpec<T> getRowsFetchSpec(
        final DatabaseClient.GenericExecuteSpec executeSpec, final Class<?> entityClass, final Class<T> resultType) {

        throw refused();
    }

    @Override
    public <T> Mono<T> upsert(final T entity) {

        throw refused();
    }

    @Override
    public <T> ReactiveUpsertOperation.ReactiveUpsert<T> upsert(final Class<T> domainType) {

        throw refused();
    }

    private static UnsupportedOperationException refused() {

        return new UnsupportedOperationException(UNCONFINABLE);
    }
}
