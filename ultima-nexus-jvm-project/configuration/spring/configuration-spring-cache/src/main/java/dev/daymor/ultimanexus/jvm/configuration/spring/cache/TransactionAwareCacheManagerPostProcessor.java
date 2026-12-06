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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache;

import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.cache.CacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;

/**
 * Bean post-processor that wraps every {@link CacheManager} bean in
 * a {@link TransactionAwareCacheManagerProxy} so that cache writes
 * and evictions performed inside a {@code @Transactional} method
 * are deferred until the surrounding transaction commits.
 *
 * <p>
 * Without this wrap, Spring's cache interceptor invokes
 * {@code Cache#put} / {@code Cache#evict} immediately when the
 * intercepted method returns — before the transaction commits. If
 * the transaction subsequently rolls back, the cache holds an
 * entity (or absence of entity) the database does not, which a
 * later read returns as a stale or non-existent value. The
 * {@code TransactionAwareCacheManagerProxy} registers a
 * {@code TransactionSynchronization} so cache mutations only land
 * on commit; when no transaction is active, mutations apply
 * immediately and the wrap is a no-op.
 * </p>
 *
 * <p>
 * Applied uniformly to every {@link CacheManager} bean in the
 * application context — including the {@code CaffeineCacheManager},
 * {@code RedisCacheManager}, and the framework's
 * {@code TwoTierCacheManager} hybrid composite. Idempotent: a bean
 * that is already a {@link TransactionAwareCacheManagerProxy}
 * (because the user supplied their own pre-wrapped manager) is
 * returned unchanged. The wrap preserves the original bean's
 * scope, qualifiers, and {@code @Primary} marker because the
 * post-processor returns the wrapped instance under the same bean
 * name.
 * </p>
 *
 * <p>
 * Wired by {@link CacheAutoConfig} only when
 * {@code ultima-nexus.cache.transaction-aware=true} (the default).
 * Disable only when you have proven the wrap is unnecessary for
 * your workload — for example when no cache operation runs inside
 * a {@code @Transactional} boundary, or when you supply your own
 * already-wrapped {@code CacheManager} bean.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * @ConditionalOnProperty(prefix = "ultima-nexus.cache", name = "transaction-aware", matchIfMissing = true)
 * static BeanPostProcessor txAware() {
 *
 *     return new TransactionAwareCacheManagerPostProcessor();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    TransactionAwareCacheManagerProxy
 * @see    CacheProperties#transactionAware()
 * @since  0.9.0
 */
public final class TransactionAwareCacheManagerPostProcessor implements BeanPostProcessor {

    @Override
    public Object postProcessAfterInitialization(final Object bean, final String beanName) {

        if (bean instanceof TransactionAwareCacheManagerProxy) {

            return bean;
        }

        if (bean instanceof final CacheManager manager) {

            return new TransactionAwareCacheManagerProxy(manager);
        }
        return bean;
    }
}
