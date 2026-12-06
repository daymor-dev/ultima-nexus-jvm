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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.EnumSet;
import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.GraphQlDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated GraphQL functional suite authenticates exactly
 * when the application secures anything, and drives the real server
 * whenever a filter must read what its requests carry.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityGraphQlFunctionalTestEmitterTest {

    /** Source package of the fixture entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the fixture entity. */
    private static final String ENTITY_NAME = "Invoice";

    /** The UUID id type the fixture entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The start of the authenticated tester accessor's body. */
    private static final String BEARER_TESTER
        = "return graphQlTester.mutate().header(\"Authorization\", \"Bearer \" + ";

    /** The property keeping the security chain on. */
    private static final String CHAIN_ENABLED = "ultima-nexus.security.filter-chain.enabled=true";

    /** The property switching the security chain off in an application that secures nothing. */
    private static final String CHAIN_DISABLED = "ultima-nexus.security.filter-chain.enabled=false";

    /** The real server the suite drives when it must authenticate. */
    private static final String RANDOM_PORT = "WebEnvironment.RANDOM_PORT";

    /** The inline property booting the reactive stack. */
    private static final String REACTIVE_STACK = "properties = \"spring.main.web-application-type=reactive\"";

    /** An application securing nothing. */
    private static final SecurityRolesResolver.SecurityRoles UNSECURED
        = new SecurityRolesResolver.SecurityRoles(List.of(), List.of(), List.of(), false, TenantResolverOption.HEADER);

    /** An application securing something, which drives the real server. */
    private static final SecurityRolesResolver.SecurityRoles SECURED
        = new SecurityRolesResolver.SecurityRoles(List.of(), List.of(), List.of(), true, TenantResolverOption.HEADER);

    /** The tenant header every document of a tenant-scoped suite carries. */
    private static final String TENANT_HEADER
        = "return graphQlTester.mutate().header(tenantHeaderName(), testTenant()).build();";

    /** The fixture token factory's short name. */
    private static final String TOKEN_FACTORY = "JwtTestFactory";

    @Test
    void shouldReturnTheInjectedTesterWhenNothingIsSecured() {

        final String code = emit(new SecurityRolesResolver.SecurityRoles(List.of(), List.of(), List.of(), false,
            TenantResolverOption.HEADER));

        assertThat(code).contains("return graphQlTester;")
            .contains(CHAIN_DISABLED)
            .doesNotContain(TOKEN_FACTORY)
            .doesNotContain("RANDOM_PORT");
    }

    @Test
    void shouldPresentTokenCarryingEveryDeclaredRoleWhenTheEntityIsSecured() {

        final String code = emit(new SecurityRolesResolver.SecurityRoles(List.of("AUDITOR"), List.of("CLERK"),
            List.of(), true, TenantResolverOption.HEADER));

        assertThat(code).contains(BEARER_TESTER + "jwtTestFactory.mintForRoles(\"AUDITOR\", \"CLERK\")).build();")
            .contains("SecuredFtTestConfig.class");
    }

    @Test
    void shouldDriveTheRealServerWhenTheApplicationIsSecured() {

        // The mock transport never runs a request through the filter chain, so the bearer token would never be
        // authenticated and every guarded field would refuse the suite.
        final String code = emit(new SecurityRolesResolver.SecurityRoles(List.of(), List.of(), List.of(), true,
            TenantResolverOption.HEADER));

        assertThat(code).contains(RANDOM_PORT)
            .contains(CHAIN_ENABLED)
            .contains("mintForRoles(\"USER\")")
            .doesNotContain(CHAIN_DISABLED);
    }

    @Test
    void shouldDriveTheRealServerWhenTheSuiteNamesItsTenantInHeader() {

        // The mock transport Boot binds without a MockMvc bean runs no servlet filter, so the tenant filter would
        // never read the header and every tenant-scoped read and write would be refused as naming no tenant.
        final String code = emit(UNSECURED, OutputAdapterKind.JPA, TenantStrategyKind.ROW_LEVEL);

        // The real server runs the application-wide security chain, which an application securing nothing switches
        // off, as its REST suites do: left on, it would refuse every document 401.
        assertThat(code).contains(RANDOM_PORT)
            .contains(TENANT_HEADER)
            .contains(CHAIN_DISABLED)
            .doesNotContain(CHAIN_ENABLED);
    }

    @Test
    void shouldDriveTheRealServerWhenTenantScopedReactiveSuiteNamesItsTenantInHeader() {

        // Act
        final String code = emit(UNSECURED, OutputAdapterKind.R2DBC, TenantStrategyKind.ROW_LEVEL);

        // Assert
        assertThat(code).contains(REACTIVE_STACK).contains(RANDOM_PORT).contains(TENANT_HEADER);
    }

    @Test
    void shouldDriveTheRealServerWhenTheSuiteRunsAsSchemaTenant() {

        // Act
        final String code = emit(UNSECURED, OutputAdapterKind.JPA, TenantStrategyKind.SCHEMA);

        // Assert
        assertThat(code).contains(RANDOM_PORT).contains(TENANT_HEADER);
    }

    @Test
    void shouldSignTheSuiteTenantIntoTheTokenAndSendNoTenantHeaderWhenTheTenantIsReadFromTheToken() {

        final String code = emit(new SecurityRolesResolver.SecurityRoles(List.of(), List.of(), List.of(), false,
            TenantResolverOption.CLAIM));

        assertThat(code)
            .contains(BEARER_TESTER
                + "jwtTestFactory.mintWithClaims(Map.of(tenantClaimName(), testTenant()), \"USER\")).build();")
            .contains(CHAIN_ENABLED)
            .contains("environment.getProperty(\"ultima-nexus.tenancy.claim-name\", \"tenant_id\")")
            .contains("TenantResolverGuard.require(\"CLAIM\"")
            .doesNotContain("tenantHeaderName");
    }

    @Test
    void shouldBootTheServletStackWhenTheEntityIsKeptByTheBlockingStore() {

        // Act
        final String code = emit(UNSECURED);

        // Assert
        assertThat(code).contains("properties = \"spring.main.web-application-type=servlet\"");
    }

    @Test
    void shouldBootTheReactiveStackWhenTheEntityIsKeptByTheReactiveStore() {

        // Act
        final String secured = emit(SECURED, OutputAdapterKind.R2DBC);
        final String unsecured = emit(UNSECURED, OutputAdapterKind.R2DBC);

        // Assert
        assertThat(secured).contains(REACTIVE_STACK).contains(RANDOM_PORT);
        assertThat(unsecured).contains(REACTIVE_STACK);
    }

    private static String emit(final SecurityRolesResolver.SecurityRoles roles) {

        return emit(roles, OutputAdapterKind.JPA);
    }

    private static String emit(final SecurityRolesResolver.SecurityRoles roles, final OutputAdapterKind store) {

        return emit(roles, store, PersistenceFlags.NONE);
    }

    private static String emit(
        final SecurityRolesResolver.SecurityRoles roles, final OutputAdapterKind store,
        final TenantStrategyKind strategy) {

        return emit(roles, store,
            new PersistenceFlags(false, false, false, TenantScope.of(true, strategy), OwnershipConfig.none()));
    }

    private static String emit(
        final SecurityRolesResolver.SecurityRoles roles, final OutputAdapterKind store, final PersistenceFlags flags) {

        return Objects
            .requireNonNull(EntityGraphQlFunctionalTestEmitter.emit(metadata(store, flags), QueryConfig.disabled(),
                "test.Processor", GenerateTestsConfig.TestProfileConfig.defaults(), roles))
            .toString();
    }

    private static EntityMetadata metadata(final OutputAdapterKind store, final PersistenceFlags flags) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/invoices")
            .persistence("invoices", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.GRAPHQL), EnumSet.of(store),
                EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, null,
                null, new GraphQlDirective("", EnumSet.noneOf(GraphQlOperation.class), true)))
            .build();
    }
}
