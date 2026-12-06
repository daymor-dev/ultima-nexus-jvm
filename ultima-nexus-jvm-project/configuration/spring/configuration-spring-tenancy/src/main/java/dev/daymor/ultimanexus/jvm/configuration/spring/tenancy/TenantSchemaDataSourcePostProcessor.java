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

import javax.sql.DataSource;

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.config.BeanPostProcessor;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantSchemaDataSource;

/**
 * Replaces every {@link DataSource} bean by a {@link TenantSchemaDataSource} over it.
 *
 * <p>
 * A bean already routed is left alone, so the replacement happens once however many configurations ask for it.
 * </p>
 *
 * {@snippet :
 *
 * BeanPostProcessor routing = new TenantSchemaDataSourcePostProcessor("public", tenantContext::getCurrentTenantId);
 * }
 *
 * @author Malcolm Rozé
 * @see    SchemaTenancyConfig
 * @since  0.9.0
 */
final class TenantSchemaDataSourcePostProcessor implements BeanPostProcessor {

    /** The schema a released connection rests on. */
    private final String defaultSchema;

    /** Reads the tenant bound to the borrowing thread. */
    private final Supplier<@Nullable String> tenant;

    TenantSchemaDataSourcePostProcessor(final String defaultSchema, final Supplier<@Nullable String> tenant) {

        this.defaultSchema = defaultSchema;
        this.tenant = tenant;
    }

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {

        if (bean instanceof final DataSource dataSource && !(bean instanceof TenantSchemaDataSource)) {

            return new TenantSchemaDataSource(dataSource, tenant, defaultSchema);
        }
        return bean;
    }
}
