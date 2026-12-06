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

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.data.repository.core.support.RepositoryFactoryBeanSupport;

/**
 * Marks the thread that initialises a Spring Data repository, the one moment a JPA session may open with no tenant.
 *
 * <p>
 * Spring Data JPA checks every JPQL {@code @Query} of a repository when it creates the repository, by opening an
 * {@code EntityManager} and parsing the query; no statement runs. Under multi-tenancy Hibernate asks for the tenant
 * as that session opens, at startup, where no request names one. {@link TenantContextIdentifierResolver} hands
 * those sessions an inert tenant while this scope is {@link #active()}, and refuses every other session that has no
 * tenant. The scope is open from the container's before-initialisation callback of a repository factory bean to its
 * after-initialisation callback, on the initialising thread only, so a bean that reads or writes rows at startup
 * without naming a tenant is refused like a request.
 * </p>
 *
 * {@snippet :
 *
 * RepositoryBootstrapTenantScope scope = new RepositoryBootstrapTenantScope();
 *
 * TenantContextIdentifierResolver resolver = new TenantContextIdentifierResolver(tenantContext, scope::active);
 * }
 *
 * @author Malcolm Rozé
 * @see    TenantContextIdentifierResolver
 * @since  0.9.0
 */
public final class RepositoryBootstrapTenantScope implements BeanPostProcessor {

    /** How many repository factory beans the current thread is initialising. */
    private final ThreadLocal<int[]> depth = ThreadLocal.withInitial(() -> new int[1]);

    /**
     * Whether the current thread is initialising a Spring Data repository.
     *
     * @return {@code true} between the initialisation callbacks of a repository factory bean.
     */
    public boolean active() {

        return depth.get()[0] > 0;
    }

    @Override
    public Object postProcessBeforeInitialization(final Object bean, final String beanName) {

        if (bean instanceof RepositoryFactoryBeanSupport<?, ?, ?>) {

            depth.get()[0]++;
        }
        return bean;
    }

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {

        if (bean instanceof RepositoryFactoryBeanSupport<?, ?, ?>) {

            final int[] count = depth.get();
            count[0]--;

            if (count[0] == 0) {

                depth.remove();
            }
        }
        return bean;
    }
}
