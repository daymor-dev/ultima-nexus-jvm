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

package dev.daymor.ultimanexus.jvm.processor.java.graphql;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link GraphQlExposurePrecondition} accepts a {@code @Secured}
 * entity whose roles the generated resolver enforces, and refuses the
 * security and model declarations the resolver cannot honour.
 *
 * @author Malcolm Rozé
 * @see    GraphQlRelationshipExposureTest
 * @since  0.9.0
 */
class GraphQlExposurePreconditionTest {

    @Test
    void shouldAcceptSecuredEntityWhoseRolesTheResolverEnforces() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted
            = graphQl().withSecurity(GraphQlExposureFixture.roles(List.of("AUDITOR"), List.of("CLERK")))
                .check(environment);

        assertThat(accepted).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptBareSecuredEntity() {

        final boolean accepted = graphQl().withSecurity(SecurityConfig.bare()).check(new FakeSourceEnvironment());

        assertThat(accepted).isTrue();
    }

    @Test
    void shouldAcceptUnsecuredEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = graphQl().check(environment);

        assertThat(accepted).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldIgnoreEntityThatPublishesNoGraphQlSchema() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = GraphQlExposureFixture.of(AdapterPlan.DEFAULT)
            .withSecurity(preAuth())
            .withFlags(owned())
            .check(environment);

        assertThat(accepted).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefusePreAuthExpressionsBecauseNoResolverArgumentMatchesThem() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = graphQl().withSecurity(preAuth()).check(environment);

        assertThat(accepted).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("@PreAuth");
    }

    @Test
    void shouldRefuseFieldAccessBecauseTheEngineWouldReturnRestrictedFieldsUnmasked() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = graphQl()
            .withSecurity(
                GraphQlExposureFixture.security(SecurityRoleMatrix.empty(), SecurityPreAuthConfig.none(), true))
            .check(environment);

        assertThat(accepted).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("fieldAccess");
    }

    @Test
    void shouldAcceptSecuredEntityOnTheReactiveStack() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final AdapterPlan reactive = GraphQlExposureFixture.plan(EnumSet.of(OutputAdapterKind.R2DBC));

        final boolean accepted
            = GraphQlExposureFixture.of(reactive).withSecurity(SecurityConfig.bare()).check(environment);

        assertThat(accepted).as("the reactive resolver returns publishers, which reactive method security guards")
            .isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefuseCollectionMappedByManyToManyOnTheReactiveStack() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final AdapterPlan reactive = GraphQlExposureFixture.plan(EnumSet.of(OutputAdapterKind.R2DBC));

        final boolean accepted = GraphQlExposureFixture.of(reactive).withManyToManyCollection().check(environment);

        assertThat(accepted).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("join table");
    }

    @Test
    void shouldAcceptCollectionMappedByManyToManyOnTheBlockingStack() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = graphQl().withManyToManyCollection().check(environment);

        assertThat(accepted).isTrue();
    }

    @Test
    void shouldRefuseOwnedEntity() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        final boolean accepted = graphQl().withFlags(owned()).check(environment);

        assertThat(accepted).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("@OwnedBy");
    }

    @Test
    void shouldRefuseGeneratedDtoOnTheBlockingStack() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final String packageName = GraphQlExposureFixture.PACKAGE_NAME;
        final DtoTypology dto
            = DtoTypology.single(ClassName.get(packageName, "OrderDto"), ClassName.get(packageName, "OrderModel"),
                ClassName.get(packageName, "OrderDtoMapper"), ClassName.get(packageName, "OrderEntityMapper"));

        final boolean accepted = graphQl().withTypology(dto).check(environment);

        assertThat(accepted).isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains("@GenerateDto");
    }

    private static GraphQlExposureFixture graphQl() {

        return GraphQlExposureFixture.of(GraphQlExposureFixture.graphQlPlan());
    }

    private static SecurityConfig preAuth() {

        return GraphQlExposureFixture.security(SecurityRoleMatrix.empty(),
            new SecurityPreAuthConfig("", "", "hasRole('X')", "", "", ""), false);
    }

    private static PersistenceFlags owned() {

        return PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, "owner", List.of(), false, "", ""));
    }
}
