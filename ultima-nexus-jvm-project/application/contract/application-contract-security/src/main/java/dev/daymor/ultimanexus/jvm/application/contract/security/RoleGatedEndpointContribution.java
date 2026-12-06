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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;

/**
 * Declares the roles a caller needs for hand-written routes.
 *
 * <p>
 * The generated routes get their role gate from {@code @Secured}, and the
 * framework's admin routes from {@code ultima-nexus.admin.*.role}. A route an
 * application writes by hand, in its own controller, had neither: a
 * {@code @PreAuthorize} on it is ignored unless the application also switches
 * method security on, and a check inside the handler is code every such route
 * has to remember. A bean implementing this interface says <em>which routes
 * need which roles</em>; the framework's filter chain enforces it, so the
 * request is refused before it reaches the controller, and no method security
 * is needed.
 * </p>
 *
 * <p>
 * A contribution only ever <em>adds</em> a requirement. A route no
 * contribution names is judged exactly as before (the entity rules, the public
 * routes, the chain's catch-all); declaring nothing changes nothing. Where a
 * requirement and a {@link PublicEndpointContribution} name the same route,
 * the requirement wins: the stricter declaration is the safe one.
 * </p>
 *
 * <p>
 * Paths are relative to the API prefix, as for {@link PublicEndpointContribution}
 * ; {@link #atApplicationRoot(List)} declares routes served outside it.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * RoleGatedEndpointContribution acceptIsAdminOnly() {
 *
 *     return () -> List.of(RoleRequirement.ofMethod("POST", "/suggestions/{id}/accept", "ADMIN"));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    RoleRequirement
 * @see    PublicEndpointContribution
 * @since  0.9.0
 */
@FunctionalInterface
public interface RoleGatedEndpointContribution {

    /**
     * The requirements this contribution adds.
     *
     * @return The requirements; never {@code null}, possibly empty.
     */
    List<RoleRequirement> roleRequirements();

    /**
     * What the paths of {@link #roleRequirements()} are relative to.
     *
     * @return The API prefix unless the contribution says otherwise.
     */
    default PublicEndpointRoot root() {

        return PublicEndpointRoot.API_PREFIX;
    }

    /**
     * A contribution gating paths served at the application root, outside the
     * API prefix.
     *
     * {@snippet :
     *
     * RoleGatedEndpointContribution gate
     *     = RoleGatedEndpointContribution.atApplicationRoot(List.of(RoleRequirement.of("/internal/**", "OPS")));
     * }
     *
     * @param  requirements The requirements, with absolute paths.
     * @return              The contribution.
     */
    static RoleGatedEndpointContribution atApplicationRoot(final List<RoleRequirement> requirements) {

        return new ApplicationRootRoleGate(requirements);
    }
}
