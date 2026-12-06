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

import io.micrometer.observation.ObservationFilter;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantObservationFilter;

/**
 * Wires the observation dimension of multi-tenancy when Micrometer
 * Observation is on the classpath.
 *
 * <p>
 * Isolated behind {@code @ConditionalOnClass} so {@link TenancyAutoConfig}
 * never references a Micrometer type directly: an application without an
 * observation pipeline still starts. When Micrometer is present this
 * registers a {@link TenantObservationFilter}, which Spring Boot's
 * observation auto-configuration applies to the application's
 * {@code ObservationRegistry} so every observation — the framework's
 * per-CRUD-operation observations and {@code http.server.requests}
 * alike — carries the active tenant as a low-cardinality dimension.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenantObservationFilter
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(ObservationFilter.class)
public class ObservationTenancyConfig {

    /**
     * Registers the tenant observation filter backed by the framework's
     * {@link TenantContext}.
     *
     * @param  tenantContext the per-thread tenant holder.
     * @return               the tenant observation filter.
     */
    @Bean
    @ConditionalOnMissingBean
    public TenantObservationFilter ultimaNexusTenantObservationFilter(final TenantContext tenantContext) {

        return new TenantObservationFilter(tenantContext);
    }
}
