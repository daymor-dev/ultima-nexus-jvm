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

import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that {@link GraphQlAccessRoles} maps each GraphQL operation onto
 * the role list the HTTP and gRPC transports map the same operation onto.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlAccessRolesTest {

    /** Read role. */
    private static final String AUDITOR = "AUDITOR";

    /** Write role. */
    private static final String CLERK = "CLERK";

    /** Delete role. */
    private static final String MANAGER = "MANAGER";

    /** A matrix naming a distinct role per category. */
    private static final SecurityRoleMatrix MATRIX
        = new SecurityRoleMatrix(List.of(AUDITOR), List.of(CLERK), List.of(MANAGER));

    @Test
    void shouldGuardBothQueriesWithTheReadRoles() {

        assertThat(GraphQlAccessRoles.rolesFor(GraphQlOperation.FIND_BY_ID, MATRIX)).containsExactly(AUDITOR);
        assertThat(GraphQlAccessRoles.rolesFor(GraphQlOperation.FIND_ALL, MATRIX)).containsExactly(AUDITOR);
    }

    @Test
    void shouldGuardTheReadByBusinessKeyWithTheReadRoles() {

        assertThat(GraphQlAccessRoles.rolesFor(GraphQlOperation.FIND_BY_BUSINESS_KEY, MATRIX)).containsExactly(AUDITOR);
    }

    @Test
    void shouldGuardCreateAndUpdateWithTheWriteRoles() {

        assertThat(GraphQlAccessRoles.rolesFor(GraphQlOperation.SAVE, MATRIX)).containsExactly(CLERK);
        assertThat(GraphQlAccessRoles.rolesFor(GraphQlOperation.UPDATE_BY_ID, MATRIX)).containsExactly(CLERK);
    }

    @Test
    void shouldGuardDeleteWithTheDeleteRoles() {

        final List<String> roles = GraphQlAccessRoles.rolesFor(GraphQlOperation.DELETE_BY_ID, MATRIX);

        assertThat(roles).containsExactly(MANAGER);
    }

    @Test
    void shouldFallBackToTheWriteRolesWhenNoDeleteRoleIsNamed() {

        final SecurityRoleMatrix matrix = new SecurityRoleMatrix(List.of(AUDITOR), List.of(CLERK), List.of());

        final List<String> roles = GraphQlAccessRoles.rolesFor(GraphQlOperation.DELETE_BY_ID, matrix);

        assertThat(roles).containsExactly(CLERK);
    }

    @Test
    void shouldGuardTheSubscriptionWithTheReadRoles() {

        final List<String> roles = GraphQlAccessRoles.subscriptionRoles(MATRIX);

        assertThat(roles).containsExactly(AUDITOR);
    }
}
