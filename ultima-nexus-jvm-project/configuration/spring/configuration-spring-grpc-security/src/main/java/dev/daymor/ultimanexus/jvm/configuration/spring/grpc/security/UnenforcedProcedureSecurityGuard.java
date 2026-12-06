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

package dev.daymor.ultimanexus.jvm.configuration.spring.grpc.security;

import java.util.List;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.Authentication;
import org.springframework.util.ClassUtils;

import dev.daymor.ultimanexus.jvm.application.contract.security.ProcedureSecurityContribution;

/**
 * Refuses to start an application whose gRPC services declare
 * per-procedure authorisation rules that nothing will enforce.
 *
 * <p>
 * A {@code @Secured} entity's generated gRPC service carries its role
 * matrix as a {@link ProcedureSecurityContribution}, and
 * {@link GrpcSecurityAutoConfig} turns those into the interceptor that
 * applies them — but only on Spring gRPC's native server, with Spring
 * Security present and the framework's security switch left on. Served any
 * other way — the switch turned off, the servlet transport, or a gRPC
 * server the application builds itself — the procedures answer every
 * caller while the entity looks secured. This turns that into a startup
 * failure naming the cause.
 * </p>
 *
 * <p>
 * The check passes whenever an {@code AuthenticationProcessInterceptor}
 * bean exists from any source, so an application supplying its own — the
 * documented way to take over the gRPC policy — is unaffected. The type is
 * looked up by name because the module it lives in is optional here: a
 * direct reference would stop this guard from loading in exactly the case
 * where that module is missing and nothing can enforce the rules.
 * </p>
 *
 * {@snippet :
 * // Leaving the framework's switch on satisfies the guard:
 * // ultima-nexus.security.filter-chain.enabled = true
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcSecurityAutoConfig
 * @since  0.9.0
 */
@AutoConfiguration(
    after = GrpcSecurityAutoConfig.class,
    afterName = "org.springframework.boot.grpc.server.autoconfigure.security."
        + "GrpcServerOAuth2ResourceServerAutoConfiguration")
@ConditionalOnClass(Authentication.class)
public class UnenforcedProcedureSecurityGuard {

    /**
     * Registers the startup check.
     *
     * <p>
     * An {@link InitializingBean} rather than a condition, because the
     * question is whether an interceptor exists <em>after</em> every
     * auto-configuration has run.
     * </p>
     *
     * @param  contributions the secured services' contributed rules.
     * @param  beanFactory   the bean factory, asked by name whether an
     *                       interceptor is registered.
     * @return               the startup check.
     */
    @Bean
    @ConditionalOnMissingBean
    public ProcedureEnforcementCheck unenforcedProcedureSecurityGuard(
        final List<ProcedureSecurityContribution> contributions, final ConfigurableListableBeanFactory beanFactory) {

        return new ProcedureEnforcementCheck(contributions, beanFactory);
    }

    /**
     * The startup check itself.
     *
     * <p>
     * A dedicated type rather than a bare {@code InitializingBean}, so the
     * {@link ConditionalOnMissingBean} guarding its registration does not
     * match the other initialising beans every context holds and back the
     * check off.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class ProcedureEnforcementCheck implements InitializingBean {

        /** Spring gRPC's security interceptor, named rather than imported. */
        private static final String INTERCEPTOR
            = "org.springframework.grpc.server.security.AuthenticationProcessInterceptor";

        /** The secured services' contributed rules. */
        private final List<ProcedureSecurityContribution> contributions;

        /** The bean factory, queried by name for an interceptor. */
        private final ConfigurableListableBeanFactory beanFactory;

        /**
         * Creates the check over the context's gRPC security beans.
         *
         * @param procedureContributions the contributed rules.
         * @param factory                the context's bean factory.
         */
        ProcedureEnforcementCheck(
            final List<ProcedureSecurityContribution> procedureContributions,
            final ConfigurableListableBeanFactory factory) {

            this.contributions = List.copyOf(procedureContributions);
            this.beanFactory = factory;
        }

        @Override
        public void afterPropertiesSet() {

            if (!contributions.isEmpty() && !isInterceptorPresent()) {

                throw new IllegalStateException(contributions.size()
                    + " gRPC services declare per-procedure authorisation rules, but no gRPC security "
                    + "interceptor is registered to enforce them — every procedure would answer any caller. The "
                    + "framework installs one on Spring gRPC's native server when Spring Security is present, so "
                    + "either 'ultima-nexus.security.filter-chain.enabled = false' switched it off, or the services "
                    + "are served another way (the servlet transport, or a server built by hand). Remove that "
                    + "setting, serve them from the native server, or define an AuthenticationProcessInterceptor "
                    + "bean of your own.");
            }
        }

        private boolean isInterceptorPresent() {

            final ClassLoader loader = beanFactory.getBeanClassLoader();

            return ClassUtils.isPresent(INTERCEPTOR, loader)
                && beanFactory.getBeanNamesForType(ClassUtils.resolveClassName(INTERCEPTOR, loader), true, false).length
                    > 0;
        }
    }
}
