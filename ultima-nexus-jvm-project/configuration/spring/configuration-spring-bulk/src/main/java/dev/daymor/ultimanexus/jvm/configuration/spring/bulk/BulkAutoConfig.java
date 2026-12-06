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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk;

import jakarta.servlet.Filter;
import jakarta.validation.Validator;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.NoOpMetricsRecorder;
import dev.daymor.ultimanexus.jvm.configuration.spring.bulk.core.BulkCoreAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk.SpringBulkTransactionExecutor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.bulk.BulkItemValidationAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;

/**
 * Spring Boot auto-configuration that wires the body-driven bulk
 * and filtered-write runtime into the application context.
 *
 * <p>
 * Registers, in dependency order:
 * </p>
 * <ul>
 * <li>The bound {@link BulkProperties} record and the stateless web helpers
 * the generated controllers depend on, registered by
 * {@link BulkCoreAutoConfig}, which this configuration follows.</li>
 * <li>The {@link BulkIdempotencyFilter} that wires HTTP
 * {@code Idempotency-Key} replay-prevention into every bulk request,
 * sharing the single framework
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore}
 * bean so the configured backend and time-to-live apply uniformly to
 * single-row and bulk idempotency.</li>
 * <li>The {@link SpringBulkTransactionExecutor} that runs the
 * per-item bulk pipeline under the application's
 * {@link PlatformTransactionManager}; the generated service
 * injects this bean and exposes it to the interface-based service
 * mixins through its {@code getBulkTransactionExecutor()}
 * accessor.</li>
 * </ul>
 *
 * <p>
 * Every bean declares {@link ConditionalOnMissingBean} so an
 * application may override any element of the stack without
 * disabling the auto-configuration as a whole. Production
 * deployments running on multiple instances select a durable
 * idempotency backend through the framework-wide
 * {@code ultima-nexus.idempotency.store} property — the same store
 * the bulk filter shares.
 * </p>
 *
 * {@snippet :
 * @Configuration
 * @Import(BulkAutoConfig.class)
 * public class MyWebConfig {
 *
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkCoreAutoConfig
 * @see    BulkProperties
 * @since  0.9.0
 */
@AutoConfiguration(after = {
    BulkCoreAutoConfig.class, JpaBulkAutoConfig.class
}, afterName = "dev.daymor.ultimanexus.jvm.configuration.spring.mvc.idempotency.IdempotencyAutoConfig")
@ConditionalOnClass(BulkProperties.class)
public class BulkAutoConfig {

    /**
     * Cascades a bulk request's validation into its items, so one invalid
     * item answers {@code 400} naming its position.
     *
     * @param  validators the application's bean validators.
     * @return            the advice.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public BulkItemValidationAdvice bulkItemValidationAdvice(final ObjectProvider<Validator> validators) {

        return new BulkItemValidationAdvice(validators);
    }

    /**
     * Default {@link BulkIdempotencyFilter} wiring HTTP
     * {@code Idempotency-Key} replay-prevention into every bulk
     * request. Scoped to the configured bulk sub-path so it never
     * inspects requests outside the bulk surface.
     *
     * <p>
     * The filter shares the single framework {@link IdempotencyStore}
     * bean — the same store that backs the single-resource write path —
     * so the chosen backend ({@code in-memory}, {@code redis}, or
     * {@code database}, selected by {@code ultima-nexus.idempotency.store})
     * and its time-to-live apply uniformly across single-row and bulk
     * idempotency. The bean is conditional on that store being present:
     * an application that does not wire the framework's idempotency
     * subsystem simply runs bulk requests without replay-prevention.
     * </p>
     *
     * @param  store      the shared framework idempotency store.
     * @param  properties the bound bulk properties (for the path
     *                    segment).
     * @return            the default filter.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(IdempotencyStore.class)
    @ConditionalOnClass(Filter.class)
    public BulkIdempotencyFilter bulkIdempotencyFilter(final IdempotencyStore store, final BulkProperties properties) {

        return new BulkIdempotencyFilter(store, properties.pathSegment());
    }

    /**
     * Installs the {@link BulkIdempotencyInterceptor} that completes the
     * {@link BulkIdempotencyFilter}.
     *
     * <p>
     * The caller (the authenticated principal) is part of the key a stored
     * response is replayed under, but where Spring Security's chain sits among
     * the servlet filters depends on how the application registers it: Spring
     * Boot sorts every {@code Filter} (registration beans and plain beans
     * alike) by order, and one without an order, such as the security chain
     * registered without Boot's {@code SecurityFilterAutoConfiguration}, gets
     * {@code Ordered.LOWEST_PRECEDENCE}, so any ordered filter runs ahead of it.
     * The filter therefore cannot rely on the principal being known. An
     * interceptor runs in the
     * dispatcher, after every servlet filter, so the principal is always the
     * authenticated one there, with or without Spring Security.
     * </p>
     *
     * @param  store the shared framework idempotency store.
     * @return       the MVC configurer adding the interceptor.
     */
    @Bean
    @ConditionalOnMissingBean(name = "bulkIdempotencyInterceptorConfigurer")
    @ConditionalOnBean(BulkIdempotencyFilter.class)
    @ConditionalOnClass(WebMvcConfigurer.class)
    public WebMvcConfigurer bulkIdempotencyInterceptorConfigurer(final IdempotencyStore store) {

        final BulkIdempotencyInterceptor interceptor = new BulkIdempotencyInterceptor(store);

        return new WebMvcConfigurer() {

            @Override
            public void addInterceptors(final InterceptorRegistry registry) {

                registry.addInterceptor(interceptor);
            }
        };
    }

    /**
     * Default {@link SpringBulkTransactionExecutor} bound to the
     * application's {@link PlatformTransactionManager}. When the
     * application declares a {@link BulkItemFlush} (the JPA
     * configuration does, for its shared entity manager) the executor
     * runs it after each per-item closure, so a malformed item's
     * constraint violation is caught and recorded against that item
     * rather than surfacing at commit. The generated service injects
     * this bean and exposes it to the interface-based service mixins
     * through its {@code getBulkTransactionExecutor()} accessor.
     *
     * @param  transactionManager the application's transaction manager.
     * @param  flushProvider      lazy provider for the per-item flush,
     *                            empty for a store that writes through.
     * @param  metricsProvider    the available metrics recorder (no-op
     *                            fallback when no metrics backend is
     *                            wired).
     * @return                    the default executor.
     */
    @Bean
    @ConditionalOnBean(PlatformTransactionManager.class)
    @ConditionalOnMissingBean
    public SpringBulkTransactionExecutor springBulkTransactionExecutor(
        final PlatformTransactionManager transactionManager, final ObjectProvider<BulkItemFlush> flushProvider,
        final ObjectProvider<MetricsRecorder> metricsProvider) {

        return new SpringBulkTransactionExecutor(transactionManager, flushProvider.getIfAvailable(),
            metricsProvider.getIfAvailable(NoOpMetricsRecorder::new));
    }
}
