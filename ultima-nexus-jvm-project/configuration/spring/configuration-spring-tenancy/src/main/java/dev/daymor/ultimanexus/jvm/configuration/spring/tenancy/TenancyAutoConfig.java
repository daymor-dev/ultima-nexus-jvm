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

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

import dev.daymor.ultimanexus.jvm.application.contract.cache.TenantContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventTenantProvider;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantIdentifierResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.ClaimTenantFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.HeaderTenantIdentifierResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantContextAccessorAdapter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantTaskDecorator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.ThreadLocalTenantContext;

/**
 * Spring Boot auto-configuration that wires the framework's
 * multi-tenancy runtime.
 *
 * <p>
 * When {@code ultima-nexus.tenancy.enabled = true} it registers the
 * thread-local {@link TenantContext} and, in a servlet application, the
 * filter binding the request's tenant, selected by
 * {@code ultima-nexus.tenancy.resolver}:
 * </p>
 * <ul>
 * <li>{@code HEADER} (default) — the {@link TenantFilter} with a
 * {@link TenantIdentifierResolver} reading the tenant header. It runs ahead
 * of the framework's CORS and security filters, so a per-tenant CORS
 * policy reads the tenant.</li>
 * <li>{@code CLAIM} — the {@link ClaimTenantFilter}, binding the tenant of
 * the caller's validated token. {@link ServletClaimTenancyConfig} places it
 * inside Spring Security's filter chain, after the authentication filters
 * and before authorization, because the tenant is read from the principal
 * that chain authenticates.</li>
 * </ul>
 *
 * <p>
 * It also publishes a {@link TenantContextAccessor} backed by the same
 * {@link TenantContext}, which activates the cache module's
 * tenant-scoped key generation for code that uses its
 * {@code EntityCache} port (gated by
 * {@code ultima-nexus.cache.tenant.enabled}) without the application
 * writing its own accessor. The Hibernate persistence wiring lives in
 * {@link HibernateTenancyConfig}, the tenant binding of generated native
 * queries in {@link NativeQueryTenancyConfig}, the observation dimension in
 * {@link ObservationTenancyConfig} and the gRPC call binding in
 * {@link GrpcTenancyConfig}, each guarded so this base configuration
 * loads even without Hibernate, Spring Data, Micrometer or a gRPC server on the
 * classpath.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    TenancyProperties
 * @since  0.9.0
 */
@AutoConfiguration(afterName = "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
@EnableConfigurationProperties(TenancyProperties.class)
@ConditionalOnProperty(prefix = "ultima-nexus.tenancy", name = "enabled", havingValue = "true")
@Import({
    HibernateTenancyConfig.class, NativeQueryTenancyConfig.class, ObservationTenancyConfig.class,
    ReactiveTenancyConfig.class, GrpcTenancyConfig.class, ScheduleTenancyConfig.class, ServletClaimTenancyConfig.class,
    SchemaTenancyConfig.class
})
public class TenancyAutoConfig {

    /**
     * Servlet-filter order placing the header tenant filter ahead of the
     * framework's CORS filter ({@code -102}) and Spring Security
     * ({@code -100}), so the tenant is bound before a per-tenant CORS
     * policy reads it.
     */
    private static final int TENANT_FILTER_ORDER = -110;

    /** The property selecting where the tenant is read from. */
    private static final String RESOLVER_PROPERTY = "resolver";

    /** The property prefix of the tenancy runtime. */
    private static final String PREFIX = "ultima-nexus.tenancy";

    /**
     * Composite-decorator order placing the tenant restore ahead of the
     * MDC decorator on the asynchronous event executor, so the
     * programmatic tenant context is bound before any later decorator
     * reads it.
     */
    private static final int TENANT_TASK_DECORATOR_ORDER = Ordered.HIGHEST_PRECEDENCE;

    /**
     * Registers the thread-local tenant holder read across the request.
     *
     * @return the tenant context.
     */
    @Bean
    @ConditionalOnMissingBean
    public TenantContext ultimaNexusTenantContext() {

        return new ThreadLocalTenantContext();
    }

    /**
     * Registers the header tenant resolver, unless the tenant is read from
     * the caller's token.
     *
     * @param  properties the bound tenancy configuration.
     * @return            the header tenant resolver.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = PREFIX, name = RESOLVER_PROPERTY, havingValue = "HEADER", matchIfMissing = true)
    public TenantIdentifierResolver ultimaNexusTenantIdentifierResolver(final TenancyProperties properties) {

        return new HeaderTenantIdentifierResolver(properties.headerName());
    }

    /**
     * Publishes the tenant context as the cache module's
     * {@link TenantContextAccessor}, activating tenant-prefixed keys
     * for code that uses the {@code EntityCache} port when the
     * application opts in through
     * {@code ultima-nexus.cache.tenant.enabled}.
     *
     * @param  tenantContext the tenant holder to expose.
     * @return               the cache-SPI accessor.
     */
    @Bean
    @ConditionalOnMissingBean
    public TenantContextAccessor ultimaNexusTenantContextAccessor(final TenantContext tenantContext) {

        return new TenantContextAccessorAdapter(tenantContext);
    }

    /**
     * Registers the tenant {@link org.springframework.core.task.TaskDecorator}
     * that restores the request thread's tenant onto the framework's
     * asynchronous event-executor threads, so an off-thread
     * {@code @TransactionalEventListener} resolves the same tenant the
     * write ran under.
     *
     * <p>
     * Ordered ahead of the framework's MDC decorator so the programmatic
     * {@link TenantContext} is restored before any decorator that reads
     * it. The decorator is collected by the event-async executor when
     * that module is present; it is inert otherwise.
     * </p>
     *
     * @param  tenantContext the thread-confined tenant holder to capture
     *                       and restore.
     * @return               the ordered tenant task decorator.
     */
    @Bean
    @Order(TENANT_TASK_DECORATOR_ORDER)
    @ConditionalOnMissingBean
    public TenantTaskDecorator ultimaNexusTenantTaskDecorator(final TenantContext tenantContext) {

        return new TenantTaskDecorator(tenantContext);
    }

    /**
     * Publishes the tenant context as the event module's
     * {@link EventTenantProvider}, so a broker mapper stamps the
     * publishing thread's tenant onto each outbound {@code EventMessage}
     * and a consumer in another process can re-establish it.
     *
     * <p>
     * Registered only when the event contract is on the classpath, so the
     * tenancy runtime does not require the event modules.
     * </p>
     *
     * @param  tenantContext the tenant holder the provider reads.
     * @return               the event tenant provider.
     */
    @Bean
    @ConditionalOnClass(EventTenantProvider.class)
    @ConditionalOnMissingBean
    public EventTenantProvider ultimaNexusEventTenantProvider(final TenantContext tenantContext) {

        return tenantContext::getCurrentTenantId;
    }

    /**
     * Registers the {@link InboundTenantBinder} that re-establishes a
     * broker message's tenant on the message-driven consumer for the
     * command's duration, so a write driven by a message from another
     * process runs under the tenant that produced it.
     *
     * <p>
     * Registered only when the event contract is on the classpath, so the
     * tenancy runtime does not require the event modules.
     * </p>
     *
     * @param  tenantContext the tenant holder the binder writes to.
     * @return               the inbound tenant binder.
     */
    @Bean
    @ConditionalOnClass(InboundTenantBinder.class)
    @ConditionalOnMissingBean
    public InboundTenantBinder ultimaNexusInboundTenantBinder(final TenantContext tenantContext) {

        return tenant -> {

            if (tenant == null) {

                return InboundTenantBinder.Scope.NONE;
            }
            tenantContext.set(tenant);
            return tenantContext::clear;
        };
    }

    /**
     * Registers the once-per-request header tenant filter, ordered ahead of
     * the CORS and security filters, in a servlet application.
     *
     * @param  tenantContext            the tenant holder the resolved
     *                                  tenant is bound into.
     * @param  tenantIdentifierResolver the strategy extracting the
     *                                  tenant from the request.
     * @param  loggingContext           the logging context the tenant id
     *                                  is bound onto.
     * @return                          the ordered tenant-filter
     *                                  registration.
     */
    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    @ConditionalOnProperty(prefix = PREFIX, name = RESOLVER_PROPERTY, havingValue = "HEADER", matchIfMissing = true)
    @ConditionalOnMissingBean(name = "ultimaNexusTenantFilterRegistration")
    public FilterRegistrationBean<TenantFilter> ultimaNexusTenantFilterRegistration(
        final TenantContext tenantContext, final TenantIdentifierResolver tenantIdentifierResolver,
        final LoggingContext loggingContext) {

        final TenantFilter filter = new TenantFilter(tenantContext, tenantIdentifierResolver, loggingContext);
        final FilterRegistrationBean<TenantFilter> registration = new FilterRegistrationBean<>(filter);

        registration.setOrder(TENANT_FILTER_ORDER);
        return registration;
    }
}
