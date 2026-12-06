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

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Ready-to-use test configuration that wires the tenancy persistence
 * substrate a {@code @DataJpaTest} slice needs to start when any mapped
 * entity is tenant-scoped.
 *
 * <p>
 * A single {@code @TenantId}-mapped entity flips the whole Hibernate
 * {@code SessionFactory} to multi-tenant mode, and a multi-tenant
 * {@code SessionFactory} refuses to build without a
 * {@link org.hibernate.context.spi.CurrentTenantIdentifierResolver}. A
 * persistence slice loads neither the application's tenant filter nor the
 * tenancy auto-configuration, so without this fixture the slice fails to
 * open an {@code EntityManager}. Importing this configuration supplies
 * what the slice is missing — the per-thread {@link TenantContext}, the
 * {@link TenantContextIdentifierResolver} that registers itself with
 * Hibernate, and the {@link TenantQueryExtension} the native queries of a
 * restorable entity bind the tenant through — so the slice builds and
 * reads, writes, restores and lists the trash of whichever tenant the test
 * binds.
 * </p>
 *
 * <p>
 * The {@link TenantContext} is the same {@link ThreadLocalTenantContext}
 * the runtime uses; a slice test binds a tenant on the test thread before
 * acting and clears it afterwards, exactly as a request would. The resolver
 * refuses a session opened with no tenant bound, and the slice opens one
 * when it begins each test's transaction, so the tenant is bound in a
 * {@code @BeforeTransaction} method rather than a {@code @BeforeEach} one.
 * The {@link RepositoryBootstrapTenantScope} lets the slice's repositories
 * check their queries at startup, where no tenant is bound. The bean is the
 * framework default, so a test that needs richer tenancy can declare its
 * own {@code TenantContext} bean to override it.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
 * import org.springframework.context.annotation.Import;
 * import org.springframework.test.context.transaction.BeforeTransaction;
 *
 * @DataJpaTest
 * @Import(TenancyDataJpaTestConfig.class)
 * class NoteRepositoryIT {
 *
 *     @BeforeTransaction
 *     void bindTenant() {
 *
 *         tenantContext.set("test-tenant");
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContextIdentifierResolver
 * @since  0.9.0
 */
@TestConfiguration(proxyBeanMethods = false)
public class TenancyDataJpaTestConfig {

    /**
     * Provides the per-thread tenant holder the slice resolves the
     * persistence tenant from.
     *
     * @return A fresh {@link ThreadLocalTenantContext}.
     */
    @Bean
    public TenantContext tenantContext() {

        return new ThreadLocalTenantContext();
    }

    /**
     * Marks the thread that initialises a repository of the slice; static
     * because it is a bean post-processor.
     *
     * @return the repository bootstrap scope.
     */
    @Bean
    public static RepositoryBootstrapTenantScope repositoryBootstrapTenantScope() {

        return new RepositoryBootstrapTenantScope();
    }

    /**
     * Provides the Hibernate tenant resolver that registers itself with
     * the slice's {@code SessionFactory} and reads the current tenant
     * from {@code tenantContext}.
     *
     * @param  tenantContext                  the per-thread tenant holder.
     * @param  repositoryBootstrapTenantScope the scope open while a
     *                                        repository initialises.
     * @return                                A
     *                                        {@link TenantContextIdentifierResolver}
     *                                        bound to {@code tenantContext}.
     */
    @Bean
    public TenantContextIdentifierResolver tenantContextIdentifierResolver(
        final TenantContext tenantContext, final RepositoryBootstrapTenantScope repositoryBootstrapTenantScope) {

        return new TenantContextIdentifierResolver(tenantContext, repositoryBootstrapTenantScope::active);
    }

    /**
     * Provides the query extension the native queries of a restorable tenant-scoped repository bind the current
     * tenant through.
     *
     * @param  tenantContext the per-thread tenant holder.
     * @return               A {@link TenantQueryExtension} bound to {@code tenantContext}.
     */
    @Bean
    public TenantQueryExtension tenantQueryExtension(final TenantContext tenantContext) {

        return new TenantQueryExtension(tenantContext);
    }
}
