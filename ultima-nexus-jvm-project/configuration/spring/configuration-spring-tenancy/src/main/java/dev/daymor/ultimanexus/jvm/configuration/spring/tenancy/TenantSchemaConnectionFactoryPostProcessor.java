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

package dev.daymor.ultimanexus.jvm.configuration.spring.tenancy;

import java.util.function.Supplier;

import io.r2dbc.spi.ConnectionFactory;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.config.BeanPostProcessor;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive.TenantSchemaConnectionFactory;

/**
 * Replaces every R2DBC {@link ConnectionFactory} bean by a {@link TenantSchemaConnectionFactory} over it, outside the
 * pool Spring Boot builds so the schema is selected on every checkout.
 *
 * <p>
 * Spring Boot's own {@code ConnectionFactoryDecorator} wraps the factory the pool opens physical connections from,
 * which would select the schema once per physical connection, so the bean itself is replaced. A factory of a database
 * other than PostgreSQL makes the application refuse to start.
 * </p>
 *
 * {@snippet :
 *
 * BeanPostProcessor routing
 *     = new TenantSchemaConnectionFactoryPostProcessor("public", tenantContext::getCurrentTenantId);
 * }
 *
 * @author Malcolm Rozé
 * @see    SchemaTenancyConfig
 * @since  0.9.0
 */
final class TenantSchemaConnectionFactoryPostProcessor implements BeanPostProcessor {

    /** The schema a released connection rests on. */
    private final String defaultSchema;

    /** Reads the tenant bound to the subscribing thread. */
    private final Supplier<@Nullable String> tenant;

    TenantSchemaConnectionFactoryPostProcessor(final String defaultSchema, final Supplier<@Nullable String> tenant) {

        this.defaultSchema = defaultSchema;
        this.tenant = tenant;
    }

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {

        if (bean instanceof final ConnectionFactory factory && !(bean instanceof TenantSchemaConnectionFactory)) {

            return TenantSchemaConnectionFactory.of(factory, tenant, defaultSchema);
        }
        return bean;
    }
}
