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

import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.spel.spi.EvaluationContextExtension;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantQueryExtension;

/**
 * Lets the native queries of generated Spring Data repositories bind the current tenant, when Spring Data is on the
 * classpath.
 *
 * <p>
 * Hibernate's tenant filter confines every query Hibernate builds, but never native SQL, so a generated native query
 * of a row-level tenant-scoped entity binds the tenant itself through {@code ?#{requireTenantId()}}. The
 * {@link TenantQueryExtension} registered here answers that expression from the {@link TenantContext} and refuses the
 * query when no tenant is bound. Isolated behind {@code @ConditionalOnClass} so an application without Spring Data
 * still starts.
 * </p>
 *
 * {@snippet :
 *
 * @Query(value = "select * from memo where deleted = true and tenant_id = ?#{requireTenantId()}", nativeQuery = true)
 * List<MemoEntity> findAllDeleted();
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantQueryExtension
 * @since  0.9.0
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass(EvaluationContextExtension.class)
public class NativeQueryTenancyConfig {

    /**
     * Registers the query extension binding the current tenant.
     *
     * @param  tenantContext the per-thread tenant holder.
     * @return               the extension Spring Data evaluates query expressions with.
     */
    @Bean
    @ConditionalOnMissingBean
    public TenantQueryExtension ultimaNexusTenantQueryExtension(final TenantContext tenantContext) {

        return new TenantQueryExtension(tenantContext);
    }
}
