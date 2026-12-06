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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;
import dev.daymor.ultimanexus.jvm.processor.common.spi.TransportBindingExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that a generated gRPC service carries its entity's {@code @Secured}
 * role matrix per procedure, and that declarations the service cannot
 * honour are refused at compile time.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GrpcSecurityTest {

    /** The annotation the reactive ownership refusal names. */
    private static final String OWNED_BY = "@OwnedBy";

    /** The processor name stamped on the generated service. */
    private static final String PROCESSOR = "com.example.StackProcessor";

    /** Read role. */
    private static final String AUDITOR = "AUDITOR";

    /** Write role. */
    private static final String CLERK = "CLERK";

    /** Delete role. */
    private static final String MANAGER = "MANAGER";

    /** The contract a secured service implements. */
    private static final String CONTRACT = "implements ProcedureSecurityContribution";

    private static SecurityConfig security(
        final SecurityRoleMatrix matrix, final SecurityPreAuthConfig preAuth, final FieldAccess fieldAccess) {

        return new SecurityConfig(true, matrix, preAuth, fieldAccess == FieldAccess.ON, CsrfMode.DISABLED,
            SecurityCorsConfig.inherit(), Map.of());
    }

    private static SecurityConfig roles(final SecurityRoleMatrix matrix) {

        return security(matrix, SecurityPreAuthConfig.none(), FieldAccess.OFF);
    }

    private static String generate(final EntityMetadata metadata) {

        return new GrpcServiceClassGenerator(metadata, PROCESSOR, TransportBindingExtensions.empty(),
            BulkConfig.disabled(), GrpcWireShape.entity()).generate().toString();
    }

    private static boolean check(final EntityMetadata metadata, final FakeSourceEnvironment environment) {

        return GrpcExposurePrecondition.check(metadata,
            FakeSourceType.of("com.example.Order", SourceShape.RECORD, List.of(), List.of()), environment);
    }

    private static PersistenceFlags owned() {

        return PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, "owner", List.of(), false, "", ""));
    }

    private static PersistenceFlags tenantScoped() {

        return new PersistenceFlags(false, false, false, TenantScope.of(true, TenantStrategyKind.ROW_LEVEL),
            OwnershipConfig.none());
    }

    /** Whether per-field authorisation is switched on. */
    private enum FieldAccess {

        /** Field-level authorisation on. */
        ON,

        /** Field-level authorisation off. */
        OFF
    }

    @Nested
    class AccessRules {

        @Test
        void shouldDeclareNoRulesWhenTheEntityIsNotSecured() {

            final String source = generate(GrpcFixtures.metadata(GrpcFixtures.fullPlan(), List.of()));

            assertThat(source).doesNotContain(CONTRACT).doesNotContain(GrpcAccessRulesEmitter.RULES_METHOD);
        }

        @Test
        void shouldGuardEachProcedureWithTheRolesOfItsOperationWhenSecured() {

            final EntityMetadata metadata = GrpcFixtures.secured(GrpcFixtures.fullPlan(),
                roles(new SecurityRoleMatrix(List.of(AUDITOR), List.of(CLERK), List.of(MANAGER))),
                PersistenceFlags.NONE);

            final String source = generate(metadata);

            assertThat(source).contains(CONTRACT)
                .contains("new ProcedureAccessRule(\"com.example.OrderService/GetOrder\", List.of(\"AUDITOR\"))")
                .contains("new ProcedureAccessRule(\"com.example.OrderService/ListOrders\", List.of(\"AUDITOR\"))")
                .contains("new ProcedureAccessRule(\"com.example.OrderService/CreateOrder\", List.of(\"CLERK\"))")
                .contains("new ProcedureAccessRule(\"com.example.OrderService/UpdateOrder\", List.of(\"CLERK\"))")
                .contains("new ProcedureAccessRule(\"com.example.OrderService/DeleteOrder\", List.of(\"MANAGER\"))");
        }

        @Test
        void shouldRequireOnlyAuthenticationWhenTheEntityNamesNoRole() {

            final EntityMetadata metadata
                = GrpcFixtures.secured(GrpcFixtures.fullPlan(), SecurityConfig.bare(), PersistenceFlags.NONE);

            final String source = generate(metadata);

            assertThat(source).contains("new ProcedureAccessRule(\"com.example.OrderService/GetOrder\", List.of())")
                .contains("new ProcedureAccessRule(\"com.example.OrderService/DeleteOrder\", List.of())");
        }

        @Test
        void shouldFallBackToTheWriteRolesWhenNoDeleteRoleIsNamed() {

            final SecurityRoleMatrix matrix = new SecurityRoleMatrix(List.of(AUDITOR), List.of(CLERK), List.of());

            final List<String> deleteRoles = GrpcAccessRulesEmitter.rolesFor(GrpcOperation.DELETE_BY_ID, matrix);

            assertThat(deleteRoles).containsExactly(CLERK);
        }

        @Test
        void shouldGuardTheBatchImportWithTheWriteRoles() {

            final SecurityRoleMatrix matrix
                = new SecurityRoleMatrix(List.of(AUDITOR), List.of(CLERK), List.of(MANAGER));

            final List<String> importRoles = GrpcAccessRulesEmitter.rolesFor(GrpcOperation.SAVE_ALL, matrix);

            assertThat(importRoles).containsExactly(CLERK);
        }
    }

    @Nested
    class Preconditions {

        @Test
        void shouldAcceptSecuredEntityWhoseRolesTheServiceEnforces() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final EntityMetadata metadata = GrpcFixtures.secured(GrpcFixtures.fullPlan(),
                roles(new SecurityRoleMatrix(List.of(AUDITOR), List.of(CLERK), List.of())), PersistenceFlags.NONE);

            final boolean accepted = check(metadata, environment);

            assertThat(accepted).isTrue();
            assertThat(environment.recorded().errors()).isEmpty();
        }

        @Test
        void shouldRefusePreAuthExpressionsBecauseNoProcedureCanEvaluateThem() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final EntityMetadata metadata = GrpcFixtures.secured(
                GrpcFixtures.fullPlan(), security(SecurityRoleMatrix.empty(),
                    new SecurityPreAuthConfig("", "", "hasRole('X')", "", "", ""), FieldAccess.OFF),
                PersistenceFlags.NONE);

            final boolean accepted = check(metadata, environment);

            assertThat(accepted).isFalse();
            assertThat(environment.recorded().errors()).singleElement().asString().contains("@PreAuth");
        }

        @Test
        void shouldRefuseFieldAccessBecauseProtobufIsNeverMasked() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final EntityMetadata metadata = GrpcFixtures.secured(GrpcFixtures.fullPlan(),
                security(SecurityRoleMatrix.empty(), SecurityPreAuthConfig.none(), FieldAccess.ON),
                PersistenceFlags.NONE);

            final boolean accepted = check(metadata, environment);

            assertThat(accepted).isFalse();
            assertThat(environment.recorded().errors()).singleElement().asString().contains("fieldAccess");
        }

        @Test
        void shouldRefuseReactiveOwnershipBecauseTheCallCarriesNoReactiveContext() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final EntityMetadata metadata
                = GrpcFixtures.secured(GrpcFixtures.reactivePlan(), SecurityConfig.disabled(), owned());

            final boolean accepted = check(metadata, environment);

            assertThat(accepted).isFalse();
            assertThat(environment.recorded().errors()).singleElement().asString().contains(OWNED_BY);
        }

        @Test
        void shouldAcceptTenantScopeBecauseTheTenantInterceptorBindsEveryCall() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final EntityMetadata metadata
                = GrpcFixtures.secured(GrpcFixtures.fullPlan(), SecurityConfig.disabled(), tenantScoped());

            final boolean accepted = check(metadata, environment);

            assertThat(accepted).isTrue();
            assertThat(environment.recorded().errors()).isEmpty();
        }

        @Test
        void shouldAcceptBlockingOwnershipBecauseTheUseCaseNarrowsEveryProcedure() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final EntityMetadata metadata
                = GrpcFixtures.secured(GrpcFixtures.fullPlan(), SecurityConfig.disabled(), owned());

            final boolean accepted = check(metadata, environment);

            assertThat(accepted).isTrue();
        }

        @Test
        void shouldIgnoreAnEntityThatPublishesNoGrpcService() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final AdapterPlan restOnly = AdapterPlan.DEFAULT;
            final EntityMetadata metadata = GrpcFixtures.secured(restOnly,
                security(SecurityRoleMatrix.empty(), SecurityPreAuthConfig.none(), FieldAccess.ON), owned());

            final boolean accepted = check(metadata, environment);

            assertThat(accepted).isTrue();
        }
    }
}
