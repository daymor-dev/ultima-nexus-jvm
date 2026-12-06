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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedWriteRules;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * How a generated command-line or messaging suite acts on an entity whose
 * fields only some roles may write.
 *
 * <p>
 * Those surfaces write as a principal the deployment configures, and one
 * configured with no role may not supply a restricted field — nor create an
 * entity that requires one. The happy path is a principal allowed to write the
 * whole row, so the suite configures the surface's principal with every role
 * a restricted field admits and sends the full body. An entity restricting no
 * write keeps the body a caller holding no role may send, and configures no
 * principal.
 * </p>
 *
 * <p>
 * The restriction is read from the entity's resolved security configuration
 * and, where the test generator resolved the entity without one, from the
 * {@code @RestrictedField} annotations its properties carry — the same source
 * the body sampler reads, so the principal's roles and the body always agree.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class CommandPrincipalSuite {

    /** The command-line principal's name property. */
    static final String CLI_NAME_PROPERTY = "ultima-nexus.cli.principal.name";

    /** The message consumers' principal name property. */
    static final String MESSAGING_NAME_PROPERTY = "ultima-nexus.messaging.consumer.principal.name";

    /** The command-line principal's roles property. */
    static final String CLI_ROLES_PROPERTY = "ultima-nexus.cli.principal.roles";

    /** The message consumers' principal roles property. */
    static final String MESSAGING_ROLES_PROPERTY = "ultima-nexus.messaging.consumer.principal.roles";

    /** FQN of the {@code @RestrictedField} annotation. */
    private static final String RESTRICTED_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.RestrictedField";

    /** The {@code @RestrictedField} member naming the roles. */
    private static final String ROLES_MEMBER = "roles";

    /** A string literal in a rendered annotation member. */
    private static final Pattern STRING_LITERAL = Pattern.compile("\"([^\"]*)\"");

    private CommandPrincipalSuite() {

        // Not instantiable
    }

    /**
     * Returns the properties configuring the surface's principal for the suite.
     *
     * <p>
     * The principal holds every role a restricted field admits, and, for an
     * {@code @OwnedBy} entity, is named as the subject the body's owner and the
     * seeded rows belong to: a command or message acts as that principal, so its
     * own rows are the only ones it may write. An entity restricting nothing and
     * owned by nobody configures no principal.
     * </p>
     *
     * @param  metadata the entity metadata.
     * @param  nameKey  the surface's principal-name property.
     * @param  rolesKey the surface's principal-roles property.
     * @return          the {@code key=value} entries to add to the test's
     *                  properties.
     */
    static
        List<String> principalProperties(final EntityMetadata metadata, final String nameKey, final String rolesKey) {

        final List<String> properties = new ArrayList<>();

        if (OwnershipTestPlan.resolve(metadata).applies()) {

            properties.add(nameKey + "=" + OwnershipTestPlan.OWNER_SUBJECT);
        }
        final Set<String> roles = restrictedRoles(metadata);

        if (!roles.isEmpty()) {

            properties.add(rolesKey + "=" + String.join(",", roles));
        }
        return List.copyOf(properties);
    }

    /**
     * Returns the create body the suite sends: every writable field when the
     * suite's principal holds the restricted fields' roles, otherwise the body
     * a caller holding none may send.
     *
     * @param  metadata the entity metadata.
     * @return          the JSON object literal, without the id.
     */
    static String saveBody(final EntityMetadata metadata) {

        if (restrictedRoles(metadata).isEmpty()) {

            return FtRequestBodyEmitter.unprivilegedBodyObject(metadata);
        }
        return FtRequestBodyEmitter.bodyObject(metadata, false);
    }

    /**
     * Returns the create body of one row of a batch the suite sends: the
     * {@link #saveBody(EntityMetadata) save body} with every unique field
     * carrying the row's own value, so the rows of one batch never collide.
     *
     * @param  metadata the entity metadata.
     * @param  row      the row's index in the batch.
     * @return          the JSON object literal, without the id.
     */
    static String saveBody(final EntityMetadata metadata, final int row) {

        final Map<String, String> values = SeedRows.values(metadata, row, Map.of());

        if (restrictedRoles(metadata).isEmpty()) {

            return FtRequestBodyEmitter.unprivilegedBodyObject(metadata, values);
        }
        return FtRequestBodyEmitter.bodyObjectWith(metadata, values);
    }

    /**
     * Returns every role a write-restricted field of the entity admits.
     *
     * @param  metadata the entity metadata.
     * @return          the roles, in first-seen order; empty when the entity
     *                  restricts no write.
     */
    static Set<String> restrictedRoles(final EntityMetadata metadata) {

        final Set<String> roles = new LinkedHashSet<>(RestrictedWriteRules.allRoles(RestrictedWriteRules.of(metadata)));

        for (final PropertyDescriptor property: metadata.properties()) {

            if (EmitterFields.isWriteRestricted(property)) {

                roles.addAll(annotatedRoles(property));
            }
        }
        return Collections.unmodifiableSet(roles);
    }

    private static Set<String> annotatedRoles(final PropertyDescriptor property) {

        final Set<String> roles = new LinkedHashSet<>();

        for (final AnnotationSpec annotation: property.annotations()) {

            if (annotation.type instanceof final ClassName className
                && RESTRICTED_FIELD_FQN.equals(className.canonicalName())) {

                for (final CodeBlock member: annotation.members.getOrDefault(ROLES_MEMBER, List.of())) {

                    final Matcher literal = STRING_LITERAL.matcher(member.toString());

                    while (literal.find()) {

                        roles.add(literal.group(1));
                    }
                }
            }
        }
        return roles;
    }
}
