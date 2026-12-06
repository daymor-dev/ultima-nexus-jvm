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
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * One role requirement for a hand-written route: the request path, the HTTP
 * methods it covers and the roles of which the caller needs at least one.
 *
 * <p>
 * The roles are written without the {@code ROLE_} prefix, exactly as
 * {@code @Secured(readRoles = "ADMIN")} writes them. A requirement never
 * names no role: a gate that asks for nothing would read as protection and
 * protect nothing, so it is refused when it is built.
 * </p>
 *
 * {@snippet :
 *
 * RoleRequirement any = RoleRequirement.of("/suggestions/{id}/accept", "ADMIN");
 *
 * RoleRequirement post = RoleRequirement.ofMethod("POST", "/suggestions/{id}/accept", "ADMIN", "EDITOR");
 * }
 *
 * @param  path    The route pattern, starting with {@code /}; Ant-style patterns are supported.
 * @param  methods The upper-case HTTP methods covered; empty means every method.
 * @param  roles   The roles of which the caller needs one; never empty.
 * @author         Malcolm Rozé
 * @see            RoleGatedEndpointContribution
 * @since          0.9.0
 */
public record RoleRequirement(String path, List<String> methods, List<String> roles) {

    /** The prefix Spring Security adds itself; a role is written without it. */
    private static final String ROLE_PREFIX = "ROLE_";

    /** What an HTTP method looks like. */
    private static final Pattern METHOD = Pattern.compile("[A-Z]+");

    /**
     * Canonical constructor validating the requirement and copying the lists.
     *
     * @param path    The route pattern.
     * @param methods The HTTP methods covered; empty means every method.
     * @param roles   The roles of which the caller needs one.
     */
    public RoleRequirement {

        Objects.requireNonNull(path, "path");

        if (!path.startsWith("/") || path.isBlank() || path.chars().anyMatch(Character::isWhitespace)) {

            throw new IllegalArgumentException(
                "A role requirement's path must start with '/' and contain no whitespace, but was '" + path + "'.");
        }
        methods = List.copyOf(methods);

        for (final String method: methods) {

            if (!METHOD.matcher(method).matches()) {

                throw new IllegalArgumentException(
                    "A role requirement's method must be an upper-case HTTP method, but was '" + method + "'.");
            }
        }
        roles = List.copyOf(roles);

        if (roles.isEmpty()) {

            throw new IllegalArgumentException("The role requirement for '" + path + "' names no role.");
        }

        for (final String role: roles) {

            if (role.isBlank() || role.startsWith(ROLE_PREFIX)) {

                throw new IllegalArgumentException("A role must be non-blank and written without the '"
                    + ROLE_PREFIX
                    + "' prefix, but the requirement for '"
                    + path
                    + "' names '"
                    + role
                    + "'.");
            }
        }
    }

    /**
     * A requirement covering every HTTP method of a route.
     *
     * @param  path  The route pattern.
     * @param  roles The roles of which the caller needs one.
     * @return       The requirement.
     */
    public static RoleRequirement of(final String path, final String... roles) {

        return new RoleRequirement(path, List.of(), List.of(roles));
    }

    /**
     * A requirement covering one HTTP method of a route.
     *
     * @param  method The upper-case HTTP method, for example {@code POST}.
     * @param  path   The route pattern.
     * @param  roles  The roles of which the caller needs one.
     * @return        The requirement.
     */
    public static RoleRequirement ofMethod(final String method, final String path, final String... roles) {

        return new RoleRequirement(path, List.of(method), List.of(roles));
    }
}
