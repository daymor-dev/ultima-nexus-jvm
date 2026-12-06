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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.java.graphql.GraphQlAccessRoles;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SecurityControllerSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;

/**
 * Guards a generated GraphQL resolver method with the roles a
 * {@code @Secured} entity's field requires.
 *
 * <p>
 * Every GraphQL operation arrives on the one GraphQL endpoint, so the
 * route rules a secured entity contributes to the HTTP filter chain cannot
 * tell one field from another. The decision is therefore taken where the
 * field is resolved: each query, mutation and subscription method carries
 * Spring Security's {@code @PreAuthorize}, which the framework's method
 * security evaluates before the method runs. A caller without a credential
 * is refused with an authentication failure and one holding none of the
 * roles with an access denial, which the GraphQL error resolvers report as
 * {@code UNAUTHORIZED} and {@code FORBIDDEN} with no data for the field.
 * </p>
 *
 * <p>
 * The roles come from {@link GraphQlAccessRoles}, which reads them from the
 * same role matrix the HTTP and gRPC transports enforce. An empty list
 * requires only an authenticated caller. An entity that is not secured gets
 * no annotation, and its fields fall to the application-wide policy the
 * endpoint itself is subject to.
 * </p>
 *
 * {@snippet :
 * MethodSpec.Builder create = MethodSpec.methodBuilder("createOrder");
 * GraphQlAuthorization.guard(create, security, List.of("CLERK"));
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlControllerClassGenerator
 * @since  0.9.0
 */
final class GraphQlAuthorization {

    /** The expression admitting any authenticated caller. */
    private static final String AUTHENTICATED = "isAuthenticated()";

    /** The {@code @PreAuthorize} member carrying the expression. */
    private static final String VALUE = "value";

    private GraphQlAuthorization() {

        // Not instantiable
    }

    /**
     * Guards the method with the given roles when the entity is secured; a
     * no-op otherwise.
     *
     * @param method   the resolver method being built.
     * @param security the entity's security configuration.
     * @param roles    the roles the field requires; empty for any
     *                 authenticated caller.
     */
    static void guard(final MethodSpec.Builder method, final SecurityConfig security, final List<String> roles) {

        if (security.enabled()) {

            method.addAnnotation(preAuthorize(roles));
        }
    }

    private static AnnotationSpec preAuthorize(final List<String> roles) {

        if (roles.isEmpty()) {

            return AnnotationSpec.builder(SpringClassNames.PRE_AUTHORIZE).addMember(VALUE, "$S", AUTHENTICATED).build();
        }
        return SecurityControllerSupport.preAuthorizeForRoles(roles);
    }
}
