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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.concurrent.atomic.AtomicReference;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidTenantException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willDoNothing;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Unit tests for {@link TenantSchemaDataSource}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class TenantSchemaDataSourceTest {

    /** The schema a connection rests on. */
    private static final String DEFAULT_SCHEMA = "app";

    /** The tenant the tests bind. */
    private static final String TENANT = "acme";

    /** The failure a schema that cannot be selected raises. */
    private static final String NO_SUCH_SCHEMA = "no such schema";

    /** The tenant bound for a test, written by the test. */
    private final AtomicReference<String> bound = new AtomicReference<>();

    /** The pool. */
    @Mock
    private DataSource pool;

    /** A borrowed connection. */
    @Mock
    private Connection connection;

    /** The routing data source under test. */
    private TenantSchemaDataSource routed;

    @BeforeEach
    void route() {

        routed = new TenantSchemaDataSource(pool, bound::get, DEFAULT_SCHEMA);
    }

    @Test
    void shouldSelectBoundTenantsSchemaBeforeConnectionIsLent() throws SQLException {

        given(pool.getConnection()).willReturn(connection);
        bound.set(TENANT);

        try (Connection lent = routed.getConnection()) {

            then(connection).should().setSchema(TENANT);
            assertThat(lent).isNotNull();
        }
    }

    @Test
    @SuppressWarnings("PMD.CloseResource")
    void shouldPutDefaultSchemaBackThenReturnConnectionOnceWhenClosedTwice() throws SQLException {

        given(pool.getConnection()).willReturn(connection);
        bound.set(TENANT);
        final Connection lent = routed.getConnection();

        lent.close();
        lent.close();

        final InOrder order = inOrder(connection);
        order.verify(connection).setSchema(TENANT);
        order.verify(connection).setSchema(DEFAULT_SCHEMA);
        order.verify(connection).close();
        then(connection).should(times(1)).close();
    }

    @Test
    void shouldLeaveDefaultSchemaAloneWhenNoTenantIsBound() throws SQLException {

        given(pool.getConnection()).willReturn(connection);

        try (Connection lent = routed.getConnection()) {

            assertThat(lent).isNotNull();
        }

        then(connection).should(never()).setSchema(any());
        then(connection).should().close();
    }

    @Test
    void shouldTreatBlankTenantAsNoTenant() throws SQLException {

        given(pool.getConnection()).willReturn(connection);
        bound.set(" ");

        routed.getConnection().close();

        then(connection).should(never()).setSchema(any());
    }

    @Test
    void shouldRefuseTenantNamingSharedSchemaBeforeConnectionIsBorrowed() {

        bound.set("public");

        assertThatThrownBy(routed::getConnection).isInstanceOf(InvalidTenantException.class);
        bound.set("pg_catalog");
        assertThatThrownBy(routed::getConnection).isInstanceOf(InvalidTenantException.class);
        verifyNoInteractions(pool);
    }

    @Test
    @SuppressWarnings("PMD.CloseResource")
    void shouldAbortConnectionThatCannotBeResetInsteadOfReturningItToPool() throws SQLException {

        given(pool.getConnection()).willReturn(connection);
        bound.set(TENANT);
        willDoNothing().given(connection).setSchema(TENANT);
        willThrow(new SQLException("broken")).given(connection).setSchema(DEFAULT_SCHEMA);
        final Connection lent = routed.getConnection();

        lent.close();

        then(connection).should().abort(any());
        then(connection).should(never()).close();
    }

    @Test
    void shouldAbortConnectionWhoseSchemaCannotBeSelectedAndRaiseTheFailure() throws SQLException {

        given(pool.getConnection()).willReturn(connection);
        bound.set(TENANT);
        willThrow(new SQLException(NO_SUCH_SCHEMA)).given(connection).setSchema(TENANT);

        assertThatThrownBy(routed::getConnection).isInstanceOf(SQLException.class).hasMessage(NO_SUCH_SCHEMA);
        then(connection).should().abort(any());
    }

    @Test
    void shouldRouteCredentialsVariantToo() throws SQLException {

        given(pool.getConnection("u", "p")).willReturn(connection);
        bound.set(TENANT);

        routed.getConnection("u", "p").close();

        then(connection).should().setSchema(TENANT);
    }

    @Test
    void shouldUnwrapToItselfAndExposeThePool() throws SQLException {

        assertThat(routed.unwrap(TenantSchemaDataSource.class)).isSameAs(routed);
        assertThat(routed.isWrapperFor(TenantSchemaDataSource.class)).isTrue();
        assertThat(routed.pool()).isSameAs(pool);
    }
}
