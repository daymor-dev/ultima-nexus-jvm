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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the read / write role names from an entity's
 * {@code @Secured} annotation so the functional-test emitter can
 * synthesise the {@code FTSecuredAccessTest} template methods
 * (required role, write-verb role) without depending on the
 * persistence-side security resolver.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SecurityRolesResolver {

    /** FQN of the {@code @Secured} annotation. */
    private static final String SECURED_ANNOTATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.Secured";

    /** {@code @Secured.readRoles} attribute name. */
    private static final String READ_ROLES = "readRoles";

    /** {@code @Secured.writeRoles} attribute name. */
    private static final String WRITE_ROLES = "writeRoles";

    /** FQN of the {@code @RestrictedField} annotation. */
    private static final String RESTRICTED_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.RestrictedField";

    /** {@code @RestrictedField.roles} attribute name. */
    private static final String RESTRICTED_ROLES = "roles";

    /** {@code @RestrictedField.onWrite} attribute name. */
    private static final String ON_WRITE = "onWrite";

    private SecurityRolesResolver() {

        // Not instantiable
    }

    /**
     * Reads the {@code readRoles} / {@code writeRoles} of the
     * entity's {@code @Secured} annotation, and the roles its
     * write-gated {@code @RestrictedField} properties admit.
     *
     * @param  type           the entity declaration
     * @param  roundTypes     the declarations in the current round, used to
     *                        see whether the application is secured at all
     * @param  tenantResolver how the application resolves a request's tenant;
     *                        reading it from the token authenticates every
     *                        request
     * @return                the resolved roles, empty lists when the
     *                        entity is not {@code @Secured} or the
     *                        attributes are absent
     */
    public static SecurityRoles resolve(
        final SourceType type, final List<? extends SourceType> roundTypes, final TenantResolverOption tenantResolver) {

        final boolean applicationSecured = anySecured(roundTypes);
        final List<String> fieldWriteRoles = fieldWriteRoles(type);
        return type.annotation(SECURED_ANNOTATION_FQN)
            .map(secured -> new SecurityRoles(secured.stringArrayValue(READ_ROLES),
                secured.stringArrayValue(WRITE_ROLES), fieldWriteRoles, applicationSecured, tenantResolver))
            .orElseGet(
                () -> new SecurityRoles(List.of(), List.of(), fieldWriteRoles, applicationSecured, tenantResolver));
    }

    // @RestrictedField.onWrite defaults to true, so an absent member still gates the write; a field
    // with onWrite = false is read-gated only and admits every caller's value.
    private static List<String> fieldWriteRoles(final SourceType type) {

        final Set<String> roles = new LinkedHashSet<>();

        for (final SourceProperty property: type.properties()) {

            property.annotation(RESTRICTED_FIELD_FQN)
                .filter(restricted -> restricted.booleanValue(ON_WRITE).orElse(true))
                .map(restricted -> restricted.stringArrayValue(RESTRICTED_ROLES))
                .ifPresent(roles::addAll);
        }
        return List.copyOf(roles);
    }

    /**
     * Returns whether any entity in the compilation declares
     * {@code @Secured}, which makes the framework's filter chain
     * authenticate <em>every</em> request.
     *
     * <p>
     * The chain is application-wide: one secured entity installs it, and it
     * ends with {@code anyRequest().authenticated()}. An entity that
     * declares no roles of its own therefore still needs a token to be
     * reachable, so its generated suite has to authenticate even though it
     * asserts no role behaviour. Deciding this per entity is what leaves an
     * unsecured entity's suite sending no credential into a locked
     * application, where every request answers {@code 401}.
     * </p>
     *
     * {@snippet :
     *
     * boolean locked = SecurityRolesResolver.anySecured(roundTypes);
     * }
     *
     * @param  types the declarations in the current round
     * @return       {@code true} when at least one — or one of their nested
     *               types — carries {@code @Secured}
     */
    public static boolean anySecured(final List<? extends SourceType> types) {

        return types.stream().anyMatch(SecurityRolesResolver::securedHere);
    }

    // Entities are commonly nested records inside one @GenerateApplication class, and the round
    // carries only root elements — so a search that does not descend sees none of them.
    private static boolean securedHere(final SourceType type) {

        return type.annotation(SECURED_ANNOTATION_FQN).isPresent()
            || type.nestedTypes().stream().anyMatch(SecurityRolesResolver::securedHere);
    }

    /**
     * The read and write role names declared on an entity's
     * {@code @Secured} annotation, and the roles its write-gated
     * {@code @RestrictedField} properties admit.
     *
     * @param  readRoles          roles allowed to read (GET / HEAD)
     * @param  writeRoles         roles allowed to write (POST / PUT / PATCH)
     * @param  fieldWriteRoles    roles admitted by the write-gated
     *                            {@code @RestrictedField} properties, in
     *                            declaration order without duplicates
     * @param  applicationSecured whether the security chain authenticates every
     *                            request of the application: an entity is
     *                            {@code @Secured}, or the tenant is read from
     *                            the caller's token
     * @param  tenantResolver     how the application resolves a request's
     *                            tenant, which decides whether every token a
     *                            suite mints carries its tenant
     * @author                    Malcolm Rozé
     * @since                     0.9.0
     */
    public record SecurityRoles(
        List<String> readRoles, List<String> writeRoles, List<String> fieldWriteRoles, boolean applicationSecured,
        TenantResolverOption tenantResolver) {

        /** Fallback role used when an entity declares no roles. */
        private static final String DEFAULT_ROLE = "USER";

        /**
         * Canonical constructor defensively copying the role lists.
         *
         * <p>
         * An application reading the tenant from the token authenticates every
         * request whether or not an entity declares a role: a request nobody
         * authenticated carries no tenant, so the chain stays on.
         * </p>
         *
         * @param readRoles          the read roles
         * @param writeRoles         the write roles
         * @param fieldWriteRoles    the write-gated field roles
         * @param applicationSecured whether an entity of the application is
         *                           secured
         * @param tenantResolver     how the application resolves the tenant
         */
        public SecurityRoles {

            Objects.requireNonNull(tenantResolver, "tenantResolver");
            applicationSecured = applicationSecured || tenantResolver.tenantFromToken();
            readRoles = List.copyOf(readRoles);
            writeRoles = List.copyOf(writeRoles);
            fieldWriteRoles = List.copyOf(fieldWriteRoles);
        }

        /**
         * Returns whether every token the suite mints must carry its tenant.
         *
         * @return {@code true} when the tenant is read from the token
         */
        public boolean tenantFromToken() {

            return tenantResolver.tenantFromToken();
        }

        /**
         * Returns the first read role, or the first write role when
         * no read role is declared, or {@code "USER"} as a last
         * resort, used as the required-role for the secured GET
         * tests.
         *
         * @return the required role name
         */
        public String requiredRole() {

            if (!readRoles.isEmpty()) {

                return readRoles.get(0);
            }

            if (!writeRoles.isEmpty()) {

                return writeRoles.get(0);
            }
            return DEFAULT_ROLE;
        }

        /**
         * Returns the first write role, or {@link #requiredRole()}
         * when no write role is declared, used as the role for the
         * secured write-verb test.
         *
         * @return the write-verb role name
         */
        public String writeRole() {

            if (!writeRoles.isEmpty()) {

                return writeRoles.get(0);
            }
            return requiredRole();
        }

        /**
         * Returns the distinct union of the read and write roles
         * (delete falls back to write, so this set authorises every
         * verb), followed by the roles of every write-gated
         * {@code @RestrictedField}. Used to mint the all-access token
         * the secured FT's behaviour-exercising tests authenticate
         * with: a fully authorised caller, whose request bodies carry
         * every writable field — a write-gated one included, which a
         * non-null column cannot be stored without. Falls back to
         * {@code ["USER"]} when no verb role is declared.
         *
         * {@snippet :
         *
         * List<String> roles = securityRoles.allRoles(); // ["USER", "PAYROLL"]
         * }
         *
         * @return the distinct role names authorising every verb and
         *         every write-gated field, in declaration order
         */
        public List<String> allRoles() {

            final Set<String> roles = new LinkedHashSet<>(readRoles);
            roles.addAll(writeRoles);

            if (roles.isEmpty()) {

                roles.add(DEFAULT_ROLE);
            }
            roles.addAll(fieldWriteRoles);
            return List.copyOf(roles);
        }
    }
}
