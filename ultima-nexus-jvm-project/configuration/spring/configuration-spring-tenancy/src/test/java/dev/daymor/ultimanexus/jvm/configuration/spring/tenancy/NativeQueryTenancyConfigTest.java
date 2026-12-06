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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.assertj.AssertableApplicationContext;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.spel.ExtensionAwareEvaluationContextProvider;
import org.springframework.data.spel.spi.EvaluationContextExtension;
import org.springframework.expression.spel.standard.SpelExpressionParser;

import dev.daymor.ultimanexus.jvm.application.contract.logging.LoggingContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.TenantQueryExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Boot-context test proving the tenancy runtime lets a generated native query bind the current tenant through Spring
 * Data's query expressions, refuses the query when no tenant is bound, system work included, and stays away from an
 * application without Spring Data.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NativeQueryTenancyConfigTest {

    /** Property enabling the tenancy runtime. */
    private static final String ENABLED = "ultima-nexus.tenancy.enabled=true";

    /** The expression a generated native query binds the tenant with. */
    private static final String TENANT_EXPRESSION = "requireTenantId()";

    /** A tenant. */
    private static final String ACME = "acme";

    /** Runner pre-loaded with the tenancy runtime and its collaborators. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(TenancyAutoConfig.class))
            .withBean(LoggingContext.class, NoOpLoggingContext::new)
            .withPropertyValues(ENABLED);

    @Test
    void shouldBindTheCurrentTenantInNativeQueryExpressionsWhenSpringDataPresent() {

        runner.run(context -> {

            final TenantContext tenantContext = context.getBean(TenantContext.class);
            tenantContext.set(ACME);

            try {

                assertThat(context).hasSingleBean(TenantQueryExtension.class);
                assertThat(evaluateTenant(context)).isEqualTo(ACME);
            } finally {

                tenantContext.clear();
            }
        });
    }

    @Test
    void shouldRefuseNativeQueryExpressionsWhenNoTenantIsBound() {

        runner.run(context -> assertThatThrownBy(() -> evaluateTenant(context))
            .hasRootCauseInstanceOf(TenantRequiredException.class));
    }

    @Test
    void shouldRefuseNativeQueryExpressionsInsideSystemWorkWhenNoTenantIsBound() {

        runner.run(context -> {

            try (SystemWorkScope.Scope _ = context.getBean(SystemWorkScope.class).enter()) {

                assertThatThrownBy(() -> evaluateTenant(context)).hasRootCauseInstanceOf(TenantRequiredException.class);
            }
        });
    }

    @Test
    void shouldNotRegisterTheQueryExtensionWithoutSpringData() {

        runner.withClassLoader(new FilteredClassLoader(EvaluationContextExtension.class))
            .run(context -> assertThat(context).hasNotFailed().doesNotHaveBean(TenantQueryExtension.class));
    }

    private static Object evaluateTenant(final AssertableApplicationContext context) {

        return new SpelExpressionParser().parseExpression(TENANT_EXPRESSION)
            .getValue(new ExtensionAwareEvaluationContextProvider(context.getBeanFactory())
                .getEvaluationContext(new Object[0]));
    }
}
