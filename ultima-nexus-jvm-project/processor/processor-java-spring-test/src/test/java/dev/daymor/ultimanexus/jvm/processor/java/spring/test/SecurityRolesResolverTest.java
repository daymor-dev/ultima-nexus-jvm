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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecurityRolesResolver}, and in particular for the
 * application-wide question it answers: the framework's filter chain ends
 * with {@code anyRequest().authenticated()}, so one {@code @Secured} entity
 * anywhere makes every generated suite need a credential.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityRolesResolverTest {

    /** FQN of the {@code @Secured} annotation the resolver looks for. */
    private static final String SECURED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Secured";

    /** The application class entities are commonly nested inside. */
    private static final String APPLICATION_FQN = "com.example.Application";

    /** A plain entity declaration. */
    private static final String ENTITY_FQN = "com.example.Order";

    /** FQN of the {@code @RestrictedField} annotation. */
    private static final String RESTRICTED_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.RestrictedField";

    /** The {@code @RestrictedField.roles} attribute. */
    private static final String ROLES = "roles";

    /** The role a write-gated field admits. */
    private static final String PAYROLL_ROLE = "PAYROLL";

    /** The role a read-gated only field admits. */
    private static final String ADMIN_ROLE = "ADMIN";

    @Test
    @DisplayName("Should report an unsecured application when no declaration carries @Secured")
    void shouldReportUnsecuredWhenNoDeclarationCarriesSecured() {

        // Act
        final boolean secured = SecurityRolesResolver.anySecured(List.of(type(ENTITY_FQN)));

        // Assert
        assertThat(secured).as("nothing declares roles, so nothing needs a credential").isFalse();
    }

    @Test
    @DisplayName("Should report a secured application when a top-level declaration carries @Secured")
    void shouldReportSecuredWhenTopLevelDeclarationCarriesSecured() {

        // Act
        final boolean secured = SecurityRolesResolver.anySecured(List.of(securedType(ENTITY_FQN)));

        // Assert
        assertThat(secured).isTrue();
    }

    @Test
    @DisplayName("Should descend into nested types, where entities are commonly declared")
    void shouldReportSecuredWhenNestedDeclarationCarriesSecured() {

        // Arrange — the round carries only root elements, so an application class holding its
        // entities as nested records hides every one of them from a search that does not descend.
        final FakeSourceType application = type(APPLICATION_FQN).withNestedType(securedType(ENTITY_FQN));

        // Act
        final boolean secured = SecurityRolesResolver.anySecured(List.of(application));

        // Assert
        assertThat(secured).as("a nested @Secured entity locks the application just the same").isTrue();
    }

    @Test
    @DisplayName("Should resolve an unsecured entity as needing a credential in a secured application")
    void shouldCarryApplicationSecuredForAnEntityDeclaringNoRoles() {

        // Arrange
        final FakeSourceType unsecured = type(ENTITY_FQN);
        final List<FakeSourceType> round = List.of(unsecured, securedType("com.example.Invoice"));

        // Act
        final SecurityRolesResolver.SecurityRoles roles
            = SecurityRolesResolver.resolve(unsecured, round, TenantResolverOption.HEADER);

        // Assert — no roles of its own, but the chain still refuses it without a token.
        assertThat(roles.readRoles()).isEmpty();
        assertThat(roles.writeRoles()).isEmpty();
        assertThat(roles.applicationSecured()).as("the chain is application-wide").isTrue();
    }

    @Test
    @DisplayName("Should authenticate every request when the tenant is read from the token")
    void shouldCarryApplicationSecuredWhenTenantIsReadFromToken() {

        // Arrange
        final FakeSourceType unsecured = type(ENTITY_FQN);

        // Act
        final SecurityRolesResolver.SecurityRoles roles
            = SecurityRolesResolver.resolve(unsecured, List.of(unsecured), TenantResolverOption.CLAIM);

        // Assert — a request nobody authenticated carries no tenant, so the chain stays on with no role declared.
        assertThat(roles.applicationSecured()).isTrue();
        assertThat(roles.tenantFromToken()).isTrue();
    }

    @Test
    @DisplayName("Should leave an application declaring no role unsecured under the header resolver")
    void shouldLeaveApplicationUnsecuredWhenTenantIsReadFromHeader() {

        // Arrange
        final FakeSourceType unsecured = type(ENTITY_FQN);

        // Act
        final SecurityRolesResolver.SecurityRoles roles
            = SecurityRolesResolver.resolve(unsecured, List.of(unsecured), TenantResolverOption.HEADER);

        // Assert
        assertThat(roles.applicationSecured()).isFalse();
        assertThat(roles.tenantFromToken()).isFalse();
    }

    @Test
    @DisplayName("Should collect the roles of write-gated fields and ignore read-gated ones")
    void shouldCollectFieldWriteRolesWhenPropertiesAreRestricted() {

        // Arrange
        final FakeSourceType payroll = restrictedType();

        // Act
        final SecurityRolesResolver.SecurityRoles roles
            = SecurityRolesResolver.resolve(payroll, List.of(payroll), TenantResolverOption.HEADER);

        // Assert — onWrite = false admits every caller's value, so its role is not needed to write.
        assertThat(roles.fieldWriteRoles()).containsExactly(PAYROLL_ROLE);
    }

    @Test
    @DisplayName("Should append the write-gated field roles to the all-access roles")
    void shouldIncludeFieldWriteRolesWhenMintingAllAccessRoles() {

        // Arrange
        final FakeSourceType payroll = restrictedType();

        // Act
        final List<String> allRoles
            = SecurityRolesResolver.resolve(payroll, List.of(payroll), TenantResolverOption.HEADER).allRoles();

        // Assert — the verb fallback comes first, then the field role, with no read-only role.
        assertThat(allRoles).containsExactly("USER", PAYROLL_ROLE);
    }

    private static FakeSourceType restrictedType() {

        final FakeSourceProperty salary = FakeSourceProperty.of("salary", "java.math.BigDecimal")
            .withAnnotation(FakeSourceAnnotation.of(RESTRICTED_FIELD_FQN).with(ROLES, List.of(PAYROLL_ROLE)));
        final FakeSourceProperty taxId = FakeSourceProperty.of("taxId", "java.lang.String")
            .withAnnotation(
                FakeSourceAnnotation.of(RESTRICTED_FIELD_FQN).with(ROLES, List.of(ADMIN_ROLE)).with("onWrite", false));
        return FakeSourceType.withProperties(ENTITY_FQN, SourceShape.RECORD, List.of(salary, taxId), List.of())
            .withAnnotation(FakeSourceAnnotation.of(SECURED_FQN).with("fieldAccess", true));
    }

    private static FakeSourceType type(final String fqn) {

        return FakeSourceType.of(fqn, SourceShape.RECORD, List.of(), List.of());
    }

    private static FakeSourceType securedType(final String fqn) {

        return type(fqn).withAnnotation(FakeSourceAnnotation.of(SECURED_FQN));
    }
}
