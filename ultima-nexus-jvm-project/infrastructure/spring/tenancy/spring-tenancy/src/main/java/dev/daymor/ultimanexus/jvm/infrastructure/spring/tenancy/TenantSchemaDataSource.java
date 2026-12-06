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

import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.util.Objects;
import java.util.function.Supplier;
import java.util.logging.Logger;

import javax.sql.DataSource;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaName;

/**
 * A {@link DataSource} that routes each connection it lends to the schema of the tenant bound to the borrowing
 * thread: the schema-per-tenant isolation of Spring Data JDBC and jOOQ.
 *
 * <p>
 * Every tenant shares the one pool of the wrapped data source. A connection borrowed while a tenant is bound has
 * its schema switched with {@link Connection#setSchema(String)} (PostgreSQL's {@code search_path}, set from a
 * validated plain name, see {@link TenantSchemaName}) before anyone uses it, and is put back on the default schema
 * when it is closed. If putting it back fails the physical connection is aborted instead of returned to the pool,
 * so no connection ever carries one tenant's schema into the next checkout. A connection borrowed while no tenant is
 * bound stays on the default schema, where the migrations and the framework's own tables live; the generated
 * adapters refuse a tenant-scoped statement with no tenant before they ask for a connection.
 * </p>
 *
 * <p>
 * A Spring transaction borrows its connection when it begins and keeps it to the end, so one transaction works in
 * one tenant's schema. The schema is a session setting set at checkout and reset at release, like the Hibernate
 * provider of the framework; behind a transaction-mode connection pooler (PgBouncer) a session setting is not safe,
 * and the transaction-scoped {@code SET LOCAL search_path} is the practice there.
 * </p>
 *
 * {@snippet :
 *
 * DataSource routed = new TenantSchemaDataSource(pool, tenantContext::getCurrentTenantId, "public");
 *
 * try (Connection connection = routed.getConnection()) {
 *
 *     // the connection's schema is the bound tenant's
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantSchemaName
 * @see    SchemaPerTenantConnectionProvider
 * @since  0.9.0
 */
public final class TenantSchemaDataSource implements DataSource {

    /** The wrapped pool. */
    private final DataSource delegate;

    /** Reads the tenant bound to the borrowing thread. */
    private final Supplier<@Nullable String> tenant;

    /** The schema a connection rests on. */
    private final String defaultSchema;

    /**
     * Creates the routing data source.
     *
     * @param delegate      the application's pool every tenant shares.
     * @param currentTenant reads the tenant bound to the calling thread, {@code null} or blank when none is.
     * @param defaultSchema the schema a connection is reset to on release, and the one no tenant may select.
     */
    public TenantSchemaDataSource(
        final DataSource delegate, final Supplier<@Nullable String> currentTenant, final String defaultSchema) {

        this.delegate = Objects.requireNonNull(delegate, "delegate");
        this.tenant = Objects.requireNonNull(currentTenant, "currentTenant");
        this.defaultSchema = Objects.requireNonNull(defaultSchema, "defaultSchema");
    }

    @Override
    public Connection getConnection() throws SQLException {

        final String schema = schemaOfTenant();
        return route(delegate.getConnection(), schema);
    }

    @Override
    public Connection getConnection(final String username, final String password) throws SQLException {

        final String schema = schemaOfTenant();
        return route(delegate.getConnection(username, password), schema);
    }

    // Validated before a connection is borrowed, so a refused identifier costs the pool nothing.
    private @Nullable String schemaOfTenant() {

        final String bound = tenant.get();

        if (bound == null || bound.isBlank()) {

            return null;
        }
        return TenantSchemaName.of(bound, defaultSchema);
    }

    private Connection route(final Connection connection, final @Nullable String schema) throws SQLException {

        if (schema == null) {

            return RoutedConnection.around(connection, null, defaultSchema);
        }

        try {

            connection.setSchema(schema);
        } catch (final SQLException failure) {

            RoutedConnection.discard(connection, failure);
            throw failure;
        }
        return RoutedConnection.around(connection, schema, defaultSchema);
    }

    /**
     * Closes the pool this data source routes, when it is closeable: the application's pool is a bean closed with
     * the context, and replacing it by this data source must keep it closing.
     *
     * @throws Exception when the pool fails to close.
     */
    @SuppressWarnings({
        "PMD.CloseResource", "PMD.SignatureDeclareThrowsException"
    })
    public void close() throws Exception {

        if (delegate instanceof final AutoCloseable closeable) {

            closeable.close();
        }
    }

    @Override
    public PrintWriter getLogWriter() throws SQLException {

        return delegate.getLogWriter();
    }

    @Override
    public void setLogWriter(final PrintWriter out) throws SQLException {

        delegate.setLogWriter(out);
    }

    @Override
    public void setLoginTimeout(final int seconds) throws SQLException {

        delegate.setLoginTimeout(seconds);
    }

    @Override
    public int getLoginTimeout() throws SQLException {

        return delegate.getLoginTimeout();
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {

        return delegate.getParentLogger();
    }

    @Override
    public <T> T unwrap(final Class<T> type) throws SQLException {

        if (type.isInstance(this)) {

            return type.cast(this);
        }
        return delegate.unwrap(type);
    }

    @Override
    public boolean isWrapperFor(final Class<?> type) throws SQLException {

        return type.isInstance(this) || delegate.isWrapperFor(type);
    }

    /**
     * Returns the pool this data source routes.
     *
     * @return the wrapped data source.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP",
        justification = "The pool is the application's own Spring-managed singleton; handing the shared reference back "
            + "is the point of the accessor, not a representation exposure.")
    public DataSource pool() {

        return delegate;
    }
}
