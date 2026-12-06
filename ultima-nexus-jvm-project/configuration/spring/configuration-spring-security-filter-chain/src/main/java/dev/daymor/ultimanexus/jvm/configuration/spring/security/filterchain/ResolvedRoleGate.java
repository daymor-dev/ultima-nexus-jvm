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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.ArrayList;
import java.util.List;

import org.springframework.http.HttpMethod;
import org.springframework.web.util.pattern.PathPatternParser;

import dev.daymor.ultimanexus.jvm.application.contract.security.RoleGatedEndpointContribution;
import dev.daymor.ultimanexus.jvm.application.contract.security.RoleRequirement;

/**
 * A role requirement resolved against the API prefix, ready for either stack's
 * matcher registry.
 *
 * <p>
 * The servlet and reactive chains share no configuration types, so the part
 * that decides <em>what is matched</em> lives here once and each applier only
 * says <em>how to register it</em>. That keeps a hand-written route gated by
 * the same patterns on both stacks.
 * </p>
 *
 * <p>
 * A gate only ever restricts, so the safe direction to err in is matching too
 * much, never too little. Its patterns are therefore parsed by a parser that
 * ignores case, and each path is matched in two spellings, with and without a
 * trailing slash: {@code /a/accept}, {@code /a/accept/} and {@code /A/Accept}
 * are all the gated route. Spring MVC and WebFlux match case-sensitively and
 * treat {@code /a} and {@code /a/} as different routes, so the extra spellings
 * only ever reach a {@code 404}; but a matcher that leaned on that default would
 * stop gating, silently, the day an application turned either behaviour on
 * again.
 * </p>
 *
 * @param  patterns The filter-visible patterns, API prefix included.
 * @param  methods  The methods covered; empty means every method.
 * @param  roles    The roles of which the caller needs one.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
record ResolvedRoleGate(List<String> patterns, List<HttpMethod> methods, List<String> roles) {

    /** The trailing separator. */
    private static final String SLASH = "/";

    /**
     * Canonical constructor copying the lists.
     *
     * @param patterns The filter-visible patterns.
     * @param methods  The methods covered; empty means every method.
     * @param roles    The roles of which the caller needs one.
     */
    ResolvedRoleGate {

        patterns = List.copyOf(patterns);
        methods = List.copyOf(methods);
        roles = List.copyOf(roles);
    }

    /**
     * Resolves every requirement of every contribution, in declaration order.
     *
     * @param  contributions The contributed requirements.
     * @param  apiPrefix     The API prefix, or the empty string.
     * @return               The resolved gates.
     */
    static List<ResolvedRoleGate> resolveAll(
        final List<RoleGatedEndpointContribution> contributions, final String apiPrefix) {

        final List<ResolvedRoleGate> gates = new ArrayList<>();

        for (final RoleGatedEndpointContribution contribution: contributions) {

            final String prefix = contribution.root().prefix(apiPrefix);

            for (final RoleRequirement requirement: contribution.roleRequirements()) {

                gates.add(resolve(requirement, prefix));
            }
        }
        return gates;
    }

    /**
     * The parser every gate pattern is parsed with: case-insensitive.
     *
     * @return A new parser.
     */
    static PathPatternParser parser() {

        final PathPatternParser parser = new PathPatternParser();
        parser.setCaseSensitive(false);

        return parser;
    }

    private static ResolvedRoleGate resolve(final RoleRequirement requirement, final String prefix) {

        final String path = prefix + requirement.path();
        final List<String> patterns = new ArrayList<>(List.of(path));

        if (!path.endsWith(SLASH) && !path.endsWith("/**")) {

            patterns.add(path + SLASH);
        }
        return new ResolvedRoleGate(patterns, requirement.methods().stream().map(HttpMethod::valueOf).toList(),
            requirement.roles());
    }
}
