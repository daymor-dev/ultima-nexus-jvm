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

import dev.daymor.ultimanexus.jvm.annotation.GraphQlOperation;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

/**
 * Picks, from a {@code @Secured} entity's role matrix, the roles each
 * published GraphQL field requires.
 *
 * <p>
 * Every field is mapped onto the role list its operation reads exactly as
 * the HTTP and gRPC transports map theirs: the two queries and the change
 * subscription onto the read roles, the create and update mutations onto
 * the write roles, and the delete mutation onto the delete roles, falling
 * back to the write roles when no delete role is named. An empty list
 * admits any authenticated caller, which is what a bare {@code @Secured}
 * means on every transport.
 * </p>
 *
 * <p>
 * The mapping is framework-neutral: the host framework's resolver generator
 * turns each list into whatever guard that framework evaluates.
 * </p>
 *
 * {@snippet :
 *
 * List<String> roles = GraphQlAccessRoles.rolesFor(GraphQlOperation.SAVE, matrix);
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlExposurePrecondition
 * @since  0.9.0
 */
public final class GraphQlAccessRoles {

    private GraphQlAccessRoles() {

        // Not instantiable
    }

    /**
     * Returns the roles the field performing the given operation requires.
     *
     * @param  operation the operation the field performs.
     * @param  matrix    the entity's role matrix.
     * @return           the granting roles; empty for any authenticated
     *                   caller.
     */
    public static List<String> rolesFor(final GraphQlOperation operation, final SecurityRoleMatrix matrix) {

        return switch (operation) {

            case FIND_BY_ID, FIND_BY_BUSINESS_KEY, FIND_ALL -> matrix.readRoles();
            case SAVE, UPDATE_BY_ID -> matrix.writeRoles();
            case DELETE_BY_ID -> matrix.effectiveDeleteRoles();
        };
    }

    /**
     * Returns the roles the change subscription requires.
     *
     * <p>
     * A subscription streams the entity's changes to the subscriber, so it
     * is a read and takes the read roles.
     * </p>
     *
     * @param  matrix the entity's role matrix.
     * @return        the granting roles; empty for any authenticated caller.
     */
    public static List<String> subscriptionRoles(final SecurityRoleMatrix matrix) {

        return matrix.readRoles();
    }
}
