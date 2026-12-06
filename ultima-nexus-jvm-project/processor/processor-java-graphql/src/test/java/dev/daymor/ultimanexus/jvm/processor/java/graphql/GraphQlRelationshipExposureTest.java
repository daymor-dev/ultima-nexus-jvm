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

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.Secured;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link GraphQlExposurePrecondition} serves a relationship field
 * only when it never hands out rows the related {@code @Secured} entity
 * would refuse the caller.
 *
 * @author Malcolm Rozé
 * @see    GraphQlExposurePreconditionTest
 * @since  0.9.0
 */
class GraphQlRelationshipExposureTest {

    /** Read role. */
    private static final String AUDITOR = "AUDITOR";

    /** Write role. */
    private static final String CLERK = "CLERK";

    /** The related entity's qualified name. */
    private static final String RELATED_TYPE_NAME
        = GraphQlExposureFixture.PACKAGE_NAME + '.' + GraphQlExposureFixture.RELATED_NAME;

    @Test
    void shouldRefuseRelationshipToSecuredEntityFromUnsecuredEntity() {

        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withType(securedRelated(CLERK)).build();

        final boolean accepted = related(SecurityConfig.disabled()).check(environment);

        assertThat(accepted).isFalse();
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("'" + GraphQlExposureFixture.RELATION_FIELD + "'");
    }

    @Test
    void shouldAcceptRelationshipWhenTheRelatedReadRolesAdmitEveryCaller() {

        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withType(securedRelated(CLERK)).build();

        final boolean accepted
            = related(GraphQlExposureFixture.roles(List.of(CLERK), List.of(CLERK))).check(environment);

        assertThat(accepted).isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefuseRelationshipWhenWritersCouldReadRowsTheRelatedEntityRefusesThem() {

        final FakeSourceEnvironment environment
            = FakeSourceEnvironment.builder().withType(securedRelated(AUDITOR)).build();

        // A mutation returns the row it wrote, so a writer the related entity does not admit could select the
        // relationship field on the response.
        final boolean accepted
            = related(GraphQlExposureFixture.roles(List.of(AUDITOR), List.of(CLERK))).check(environment);

        assertThat(accepted).isFalse();
    }

    @Test
    void shouldAcceptRelationshipToUnsecuredEntity() {

        final FakeSourceEnvironment environment = FakeSourceEnvironment.builder()
            .withType(FakeSourceType.of(RELATED_TYPE_NAME, SourceShape.RECORD, List.of(), List.of()))
            .build();

        final boolean accepted = related(SecurityConfig.disabled()).check(environment);

        assertThat(accepted).isTrue();
    }

    private static GraphQlExposureFixture related(final SecurityConfig security) {

        return GraphQlExposureFixture.of(GraphQlExposureFixture.graphQlPlan())
            .withRelationship()
            .withSecurity(security);
    }

    private static FakeSourceType securedRelated(final String readRole) {

        return FakeSourceType.of(RELATED_TYPE_NAME, SourceShape.RECORD, List.of(), List.of())
            .withAnnotation(FakeSourceAnnotation.of(Secured.class.getName()).with("readRoles", List.of(readRole)));
    }
}
