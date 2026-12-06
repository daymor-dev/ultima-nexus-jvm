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

import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.spel.ExtensionAwareEvaluationContextProvider;
import org.springframework.expression.EvaluationException;
import org.springframework.expression.spel.standard.SpelExpressionParser;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link TenantQueryExtension}, which answers the tenant expression of a generated native query.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantQueryExtensionTest {

    /** The expression a generated native query binds the tenant with. */
    private static final String EXPRESSION = "requireTenantId()";

    /** A tenant. */
    private static final String ACME = "acme";

    /** The tenant holder under the extension. */
    private final TenantContext tenantContext = new ThreadLocalTenantContext();

    @AfterEach
    void unbind() {

        tenantContext.clear();
    }

    @Test
    void shouldAnswerTheBoundTenantWhenQueryExpressionAsks() {

        // Arrange
        tenantContext.set(ACME);

        // Act
        final Object tenant = evaluate(new TenantQueryExtension(tenantContext));

        // Assert
        assertThat(tenant).isEqualTo(ACME);
    }

    @Test
    void shouldRefuseTheQueryWhenNoTenantIsBound() {

        // Arrange
        final TenantQueryExtension extension = new TenantQueryExtension(tenantContext);

        // Act / Assert
        assertThatThrownBy(() -> evaluate(extension)).hasRootCauseInstanceOf(TenantRequiredException.class);
    }

    @Test
    void shouldRefuseTheQueryInsideSystemWorkWhenNoTenantIsBound() {

        // Arrange
        final ThreadLocalSystemWorkScope systemWork = new ThreadLocalSystemWorkScope();
        final TenantQueryExtension extension = new TenantQueryExtension(tenantContext);

        // Act / Assert
        try (SystemWorkScope.Scope _ = systemWork.enter()) {

            assertThatThrownBy(() -> evaluate(extension)).hasRootCauseInstanceOf(TenantRequiredException.class);
        }
    }

    @Test
    void shouldRefuseTheReservedSystemTenantAsTheResolverDoes() {

        // Arrange
        final TenantQueryExtension extension = new TenantQueryExtension(tenantContext);
        tenantContext.set(TenantContextIdentifierResolver.SYSTEM_TENANT);

        // Act / Assert
        assertThatThrownBy(() -> evaluate(extension)).hasRootCauseInstanceOf(TenantRequiredException.class);
    }

    @Test
    void shouldExposeNothingThatCouldChangeTheTenant() {

        // Arrange
        final TenantQueryExtension extension = new TenantQueryExtension(tenantContext);
        tenantContext.set(ACME);

        // Act / Assert
        assertThatThrownBy(() -> new SpelExpressionParser().parseExpression("set('globex')")
            .getValue(
                new ExtensionAwareEvaluationContextProvider(List.of(extension)).getEvaluationContext(new Object[0])))
            .isInstanceOf(EvaluationException.class);
        assertThat(tenantContext.requireTenantId()).isEqualTo(ACME);
    }

    @Test
    void shouldGiveDataJpaSliceTheExtensionBoundToItsTenantContext() {

        // Arrange
        final TenancyDataJpaTestConfig config = new TenancyDataJpaTestConfig();
        final TenantContext sliceContext = config.tenantContext();
        sliceContext.set(ACME);

        // Act
        final Object tenant = evaluate(config.tenantQueryExtension(sliceContext));

        // Assert
        assertThat(tenant).isEqualTo(ACME);
        sliceContext.clear();
    }

    private static Object evaluate(final TenantQueryExtension extension) {

        return new SpelExpressionParser().parseExpression(EXPRESSION)
            .getValue(
                new ExtensionAwareEvaluationContextProvider(List.of(extension)).getEvaluationContext(new Object[0]));
    }
}
