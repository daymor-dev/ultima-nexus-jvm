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

package dev.daymor.ultimanexus.jvm.configuration.spring.featureflag;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.reactive.HandlerMapping;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFlagEvaluatorHolder;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.ConfigFeatureFlagProvider;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.DelegatingReactiveFeatureFlagPort;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrides;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.TenantFlagContextFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.featureflag.FeatureFlagInterceptor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.featureflag.FeatureFlagWebMvcConfigurer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.featureflag.ReactiveFeatureFlagFilter;

/**
 * Wires the feature-flag surface.
 *
 * <p>
 * The configuration-backed provider is registered only when nothing else
 * supplies a {@link FeatureFlagPort}, so adding a managed backend to the
 * classpath replaces the default without any change to annotated source
 * — which is the whole point of gating capabilities behind a neutral
 * port.
 * </p>
 *
 * <p>
 * The tenant seam is optional. An application without multi-tenancy gets
 * an evaluation subject carrying no tenant, and a tenant-confined rule
 * simply never matches there, rather than the wiring failing to start.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(ConfigFeatureFlagProvider.class)
@ConditionalOnProperty(prefix = "ultima-nexus.feature-flags", name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(FeatureFlagProperties.class)
public class FeatureFlagAutoConfig {

    /**
     * Registers the configuration-backed evaluation backend.
     *
     * <p>
     * Rules are read through a supplier rather than captured, so a
     * refreshable configuration source changes a flag without a restart.
     * When a writable override store is configured, its overrides are merged
     * over the configured rules on every evaluation.
     * </p>
     *
     * @param  properties the configured flag rules.
     * @param  overrides  the runtime overrides, absent without a store.
     * @return            the configuration-backed port.
     */
    @Bean
    @ConditionalOnMissingBean(FeatureFlagPort.class)
    public FeatureFlagPort featureFlagPort(
        final FeatureFlagProperties properties, final ObjectProvider<FlagOverrides> overrides) {

        final FlagOverrides runtime = overrides.getIfAvailable();

        if (runtime == null) {

            return new ConfigFeatureFlagProvider(properties::toRules, properties.defaultWhenUndefined());
        }
        return new ConfigFeatureFlagProvider(() -> runtime.mergedOver(properties.toRules()),
            properties.defaultWhenUndefined());
    }

    /**
     * Registers the reactive peer over whichever backend is installed.
     *
     * @param  delegate the blocking evaluation backend.
     * @return          the reactive port.
     */
    @Bean
    @ConditionalOnMissingBean(ReactiveFeatureFlagPort.class)
    public ReactiveFeatureFlagPort reactiveFeatureFlagPort(final FeatureFlagPort delegate) {

        return new DelegatingReactiveFeatureFlagPort(delegate);
    }

    /**
     * Registers the factory that builds the evaluation subject from the
     * tenant bound to the current unit of work.
     *
     * @param  tenantContext the tenant seam, absent in a single-tenant
     *                       application.
     * @return               the subject factory.
     */
    @Bean
    @ConditionalOnMissingBean(TenantFlagContextFactory.class)
    public TenantFlagContextFactory tenantFlagContextFactory(final ObjectProvider<TenantContext> tenantContext) {

        return new TenantFlagContextFactory(tenantContext.getIfAvailable());
    }

    /**
     * Publishes the flag evaluation the generated frontends read, registered
     * only when the frontend contract is on the classpath.
     *
     * <p>
     * The holder lives in a nested configuration rather than behind a
     * {@code @ConditionalOnClass} on the factory method itself. The method's
     * return type <em>is</em> the optional class, so the container has to load
     * that signature before it can evaluate any condition on the method — a
     * backend-only application, which does not ship the frontend contract,
     * would fail to start with a {@code ClassNotFoundException} instead of
     * quietly skipping the bean. Guarding the enclosing class keeps the whole
     * signature unread until the class is present.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @AutoConfiguration
    @ConditionalOnClass(UiFlagEvaluatorHolder.class)
    public static class FrontendFlagConfiguration {

        /**
         * Teaches the generated frontends which gated controls to offer.
         *
         * <p>
         * Both renderers resolve their controls through static helpers that
         * cannot be injected, so the evaluation is published through a holder
         * they read. Without it a gated button would still be drawn and would
         * fail with a {@code 404} when pressed — the backend stays the
         * authority, but the UI would be advertising a capability the caller
         * does not have.
         * </p>
         *
         * @param  featureFlags   the evaluation backend.
         * @param  contextFactory builds the evaluation subject.
         * @return                the published evaluation.
         */
        @Bean
        @ConditionalOnMissingBean(UiFlagEvaluatorHolder.class)
        public UiFlagEvaluatorHolder uiFlagEvaluatorHolder(
            final FeatureFlagPort featureFlags, final TenantFlagContextFactory contextFactory) {

            return new UiFlagEvaluatorHolder(flag -> featureFlags.isEnabled(flag, contextFactory.current()));
        }
    }

    /**
     * Registers the servlet-side gate.
     *
     * <p>
     * Without this the marker the code generator stamps onto a gated
     * controller would be inert and the endpoint would serve its data
     * with the flag off, so the registration is what makes the gate
     * real.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @AutoConfiguration
    @ConditionalOnClass(FeatureFlagInterceptor.class)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    public static class ServletGateConfiguration {

        /**
         * Creates the request-time gate.
         *
         * @param  featureFlags   the evaluation backend.
         * @param  contextFactory builds the evaluation subject.
         * @return                the interceptor.
         */
        @Bean
        @ConditionalOnMissingBean(FeatureFlagInterceptor.class)
        public FeatureFlagInterceptor featureFlagInterceptor(
            final FeatureFlagPort featureFlags, final TenantFlagContextFactory contextFactory) {

            return new FeatureFlagInterceptor(featureFlags, contextFactory);
        }

        /**
         * Applies the gate to every request path.
         *
         * @param  interceptor the request-time gate.
         * @return             the configurer registering it.
         */
        @Bean
        @ConditionalOnMissingBean(FeatureFlagWebMvcConfigurer.class)
        public FeatureFlagWebMvcConfigurer featureFlagWebMvcConfigurer(final FeatureFlagInterceptor interceptor) {

            return new FeatureFlagWebMvcConfigurer(interceptor);
        }
    }

    /**
     * Registers the reactive-side gate.
     *
     * <p>
     * The code generator stamps the same marker whichever transport a
     * controller targets, so a reactive application needs a gate of its
     * own — without one the marker is inert there and a disabled
     * capability keeps serving, exactly the failure the servlet
     * registration prevents on the blocking stack.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @AutoConfiguration
    @ConditionalOnClass(ReactiveFeatureFlagFilter.class)
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    public static class ReactiveGateConfiguration {

        /**
         * Creates the reactive request-time gate.
         *
         * @param  handlerMapping resolves the handler a request reaches.
         * @param  featureFlags   the evaluation backend.
         * @return                the reactive filter.
         */
        @Bean
        @ConditionalOnMissingBean(ReactiveFeatureFlagFilter.class)
        public ReactiveFeatureFlagFilter reactiveFeatureFlagFilter(
            @Qualifier("requestMappingHandlerMapping") final HandlerMapping handlerMapping,
            final FeatureFlagPort featureFlags) {

            return new ReactiveFeatureFlagFilter(handlerMapping, featureFlags);
        }
    }
}
