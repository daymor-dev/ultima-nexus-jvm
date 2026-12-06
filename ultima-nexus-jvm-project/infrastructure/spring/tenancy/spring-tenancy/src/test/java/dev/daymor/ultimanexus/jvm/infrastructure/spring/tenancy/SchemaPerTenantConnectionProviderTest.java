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
import java.util.HashMap;
import java.util.Map;

import javax.sql.DataSource;

import org.hibernate.cfg.AvailableSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidTenantException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link SchemaPerTenantConnectionProvider}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class SchemaPerTenantConnectionProviderTest {

    /** Default schema a released connection is reset to. */
    private static final String DEFAULT_SCHEMA = "public";

    /** A tenant schema fixture. */
    private static final String TENANT = "acme";

    /** The shared pool. */
    @Mock
    private DataSource dataSource;

    /** A borrowed connection. */
    @Mock
    private Connection connection;

    @Test
    @SuppressWarnings("PMD.CloseResource")
    void shouldSwitchSchemaToTenantOnGetConnection() throws SQLException {

        // Arrange
        given(dataSource.getConnection()).willReturn(connection);
        final SchemaPerTenantConnectionProvider provider
            = new SchemaPerTenantConnectionProvider(dataSource, DEFAULT_SCHEMA);

        // Act
        final Connection result = provider.getConnection(TENANT);

        // Assert
        assertThat(result).isSameAs(connection);
        then(connection).should().setSchema(TENANT);
    }

    @Test
    void shouldRefuseTenantNamingSharedSchemaBeforeBorrowingConnection() throws SQLException {

        // Arrange
        final SchemaPerTenantConnectionProvider provider
            = new SchemaPerTenantConnectionProvider(dataSource, DEFAULT_SCHEMA);

        // Act + Assert
        assertThatThrownBy(() -> provider.getConnection(DEFAULT_SCHEMA)).isInstanceOf(InvalidTenantException.class);
        assertThatThrownBy(() -> provider.getConnection("pg_catalog")).isInstanceOf(InvalidTenantException.class);
        then(dataSource).should(never()).getConnection();
    }

    @Test
    @SuppressWarnings("PMD.CloseResource")
    void shouldLeaveDefaultSchemaAloneForWorkOfNoTenant() throws SQLException {

        // Arrange
        given(dataSource.getConnection()).willReturn(connection);
        final SchemaPerTenantConnectionProvider provider
            = new SchemaPerTenantConnectionProvider(dataSource, DEFAULT_SCHEMA);

        // Act
        final Connection result = provider.getConnection(TenantContextIdentifierResolver.SYSTEM_TENANT);

        // Assert
        assertThat(result).isSameAs(connection);
        then(connection).should(never()).setSchema(any());
    }

    @Test
    void shouldResetSchemaAndCloseOnRelease() throws SQLException {

        // Arrange
        final SchemaPerTenantConnectionProvider provider
            = new SchemaPerTenantConnectionProvider(dataSource, DEFAULT_SCHEMA);

        // Act
        provider.releaseConnection(TENANT, connection);

        // Assert
        then(connection).should().setSchema(DEFAULT_SCHEMA);
        then(connection).should().close();
    }

    @Test
    void shouldRegisterItselfUnderHibernateMultiTenantSetting() {

        // Arrange
        final SchemaPerTenantConnectionProvider provider
            = new SchemaPerTenantConnectionProvider(dataSource, DEFAULT_SCHEMA);
        final Map<String, Object> properties = new HashMap<>();

        // Act
        provider.customize(properties);

        // Assert
        assertThat(properties).containsEntry(AvailableSettings.MULTI_TENANT_CONNECTION_PROVIDER, provider);
    }

    @Test
    void shouldUnwrapToItself() {

        // Arrange
        final SchemaPerTenantConnectionProvider provider
            = new SchemaPerTenantConnectionProvider(dataSource, DEFAULT_SCHEMA);

        // Act + Assert
        assertThat(provider.isUnwrappableAs(SchemaPerTenantConnectionProvider.class)).isTrue();
        assertThat(provider.unwrap(SchemaPerTenantConnectionProvider.class)).isSameAs(provider);
    }
}
