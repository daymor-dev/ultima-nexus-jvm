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

package dev.daymor.ultimanexus.jvm.infrastructure.jooq;

import java.sql.Connection;
import java.util.concurrent.atomic.AtomicInteger;

import org.jooq.ConnectionProvider;
import org.jooq.DSLContext;
import org.jooq.SQLDialect;
import org.jooq.exception.DataAccessException;
import org.jooq.impl.DSL;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests of {@link JooqTenancy#schema(TenantContext)}: the schema strategy states no tenant predicate, and still
 * fails closed.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JooqTenancySchemaTest {

    /** The statement the tests run. */
    private static final String SQL = "select 1";

    /** The tenant the tests bind. */
    private static final String TENANT = "acme";

    /** Counts the connections asked of the pool. */
    private final AtomicInteger acquired = new AtomicInteger();

    /** The pool: it counts and lends nothing, so a statement that reaches it fails with a data access error. */
    private final ConnectionProvider pool = new ConnectionProvider() {

        @Override
        public Connection acquire() {

            acquired.incrementAndGet();
            throw new DataAccessException("no database in a unit test");
        }

        @Override
        public void release(final Connection connection) {

            // Nothing was lent
        }
    };

    /** The tenant context of the current unit of work. */
    private final TenantContext tenant = new ThreadLocalTenant();

    @Test
    void shouldRefuseStatementWithoutTenantBeforeConnectionIsAskedFor() {

        final DSLContext dsl = DSL.using(pool, SQLDialect.POSTGRES);
        final DSLContext confined = JooqTenancy.schema(tenant).confine(dsl);

        assertThatThrownBy(() -> confined.fetch(SQL)).isInstanceOf(TenantRequiredException.class);
        assertThat(acquired).hasValue(0);
    }

    @Test
    void shouldReachPoolWhenTenantIsBound() {

        final DSLContext confined = JooqTenancy.schema(tenant).confine(DSL.using(pool, SQLDialect.POSTGRES));
        tenant.set(TENANT);

        assertThatThrownBy(() -> confined.fetch(SQL)).isInstanceOf(DataAccessException.class);
        assertThat(acquired).hasValue(1);
    }

    @Test
    void shouldReturnContextUnchangedUnderRowLevelTenancy() {

        final DSLContext dsl = DSL.using(pool, SQLDialect.POSTGRES);

        assertThat(JooqTenancy.of(tenant).confine(dsl)).isSameAs(dsl);
    }
}
