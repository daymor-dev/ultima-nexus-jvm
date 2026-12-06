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
import java.util.Map;
import java.util.Objects;

import javax.sql.DataSource;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.hibernate.cfg.AvailableSettings;
import org.hibernate.engine.jdbc.connections.spi.MultiTenantConnectionProvider;
import org.springframework.boot.hibernate.autoconfigure.HibernatePropertiesCustomizer;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantSchemaName;

/**
 * Hibernate {@link MultiTenantConnectionProvider} that realises
 * schema-per-tenant isolation over a single shared {@link DataSource}.
 *
 * <p>
 * Every tenant shares one connection pool; each borrowed connection has
 * its active schema switched to the tenant's schema via
 * {@link Connection#setSchema(String)} before use and reset to the
 * default schema on release, so a pooled connection never leaks one
 * tenant's schema into the next checkout. The tenant identifier is
 * resolved upstream by {@link TenantContextIdentifierResolver} and
 * passed here by Hibernate. It is validated as a schema name first ({@link TenantSchemaName}): an identifier that
 * is not a plain name, or that names a shared schema such as {@code public}, is refused before a connection is
 * borrowed.
 * </p>
 *
 * <p>
 * Registering this bean alongside the
 * {@link TenantContextIdentifierResolver} switches Hibernate from
 * row-level to schema isolation: no tenant-discriminator column is read,
 * the connection's schema does the partitioning. Implementing
 * {@link HibernatePropertiesCustomizer} installs this provider under
 * {@link AvailableSettings#MULTI_TENANT_CONNECTION_PROVIDER} the way
 * Spring Boot recognises.
 * </p>
 *
 * {@snippet :
 *
 * MultiTenantConnectionProvider<String> provider = new SchemaPerTenantConnectionProvider(dataSource, "public");
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContextIdentifierResolver
 * @since  0.9.0
 */
@SuppressFBWarnings(
    value = "SE_TRANSIENT_FIELD_NOT_RESTORED",
    justification = "Hibernate's Service contract inherits Serializable, but a connection provider holding a live "
        + "pooled DataSource is a singleton Spring bean that is never serialized; the transient DataSource has no "
        + "meaningful serialized form to restore.")
public final class SchemaPerTenantConnectionProvider
    implements MultiTenantConnectionProvider<String>, HibernatePropertiesCustomizer {

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /** The shared connection pool every tenant borrows from. */
    private final transient DataSource dataSource;

    /** The schema a released connection is reset to. */
    private final String defaultSchema;

    /**
     * Creates a provider over {@code dataSource}, resetting released
     * connections to {@code defaultSchema}.
     *
     * @param dataSource    the shared connection pool.
     * @param defaultSchema the schema a connection is reset to on
     *                      release (the baseline schema).
     */
    public SchemaPerTenantConnectionProvider(final DataSource dataSource, final String defaultSchema) {

        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
        this.defaultSchema = Objects.requireNonNull(defaultSchema, "defaultSchema");
    }

    @Override
    public Connection getAnyConnection() throws SQLException {

        return dataSource.getConnection();
    }

    @Override
    public void releaseAnyConnection(final Connection connection) throws SQLException {

        connection.setSchema(defaultSchema);
        connection.close();
    }

    @Override
    public Connection getConnection(final String tenantIdentifier) throws SQLException {

        if (TenantContextIdentifierResolver.SYSTEM_TENANT.equals(tenantIdentifier)) {

            // Work of no tenant (the outbox relay, the repository check) reads the framework's own tables, which
            // live in the default schema; a tenant's tables are not there.
            return getAnyConnection();
        }
        final String schema = TenantSchemaName.of(tenantIdentifier, defaultSchema);
        final Connection connection = getAnyConnection();
        connection.setSchema(schema);
        return connection;
    }

    @Override
    public void releaseConnection(final String tenantIdentifier, final Connection connection) throws SQLException {

        releaseAnyConnection(connection);
    }

    @Override
    public boolean supportsAggressiveRelease() {

        return false;
    }

    @Override
    public boolean isUnwrappableAs(final Class<?> unwrapType) {

        return MultiTenantConnectionProvider.class.equals(unwrapType)
            || SchemaPerTenantConnectionProvider.class.equals(unwrapType);
    }

    @Override
    public <T> T unwrap(final Class<T> unwrapType) {

        if (isUnwrappableAs(unwrapType)) {

            return unwrapType.cast(this);
        }
        throw new UnsupportedOperationException("Cannot unwrap to " + unwrapType.getName());
    }

    @Override
    public void customize(final Map<String, Object> hibernateProperties) {

        hibernateProperties.put(AvailableSettings.MULTI_TENANT_CONNECTION_PROVIDER, this);
    }
}
