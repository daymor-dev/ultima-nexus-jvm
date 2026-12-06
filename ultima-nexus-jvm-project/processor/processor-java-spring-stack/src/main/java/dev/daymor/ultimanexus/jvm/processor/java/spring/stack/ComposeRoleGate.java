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

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

/**
 * Renders the role sets the generated screens gate their write actions on.
 *
 * <p>
 * The entity's {@code @Secured} declaration reaches the backend as a filter chain and
 * reaches the screens as these literals, so one declaration decides both. Withholding a
 * button is a usability decision and never a defence — the server authorises every call on
 * its own, and the gate exists only to stop offering an action whose sole outcome is a
 * refusal.
 * </p>
 *
 * {@snippet :
 *
 * ComposeRoleGate gate = new ComposeRoleGate(metadata);
 *
 * String writes = gate.writeRoles(); // setOf("ADMIN")
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ComposeRoleGate {

    /** The Kotlin expression for "this action names no roles", which reads as a grant. */
    private static final String NO_ROLES = "emptySet()";

    /** The entity whose declaration the gates are rendered from. */
    private final EntityMetadata metadata;

    /**
     * Creates a gate over the entity's declared security.
     *
     * @param metadata the entity the screens are generated for.
     */
    ComposeRoleGate(final EntityMetadata metadata) {

        this.metadata = metadata;
    }

    /**
     * The roles a create or edit action is restricted to.
     *
     * @return the Kotlin set literal.
     */
    String writeRoles() {

        return literal(matrix().writeRoles());
    }

    /**
     * The roles a delete action is restricted to.
     *
     * @return the Kotlin set literal.
     */
    String deleteRoles() {

        return literal(matrix().effectiveDeleteRoles());
    }

    /**
     * The entity's declared role matrix, empty when it declares no security.
     *
     * @return the role matrix.
     */
    private SecurityRoleMatrix matrix() {

        final SecurityConfig security = metadata.dtoContext().securityConfig();

        if (!security.enabled()) {

            return SecurityRoleMatrix.empty();
        }
        return security.roleMatrix();
    }

    /**
     * Renders a role list as the Kotlin set literal the generated gate reads.
     *
     * <p>
     * An empty list emits {@link #NO_ROLES}, which the runtime treats as a grant: an
     * entity that restricts nothing keeps offering every action to everyone.
     * </p>
     *
     * @param  roles the declared roles, possibly empty.
     * @return       the Kotlin expression.
     */
    static String literal(final List<String> roles) {

        if (roles.isEmpty()) {

            return NO_ROLES;
        }
        return "setOf(" + KotlinLiterals.strings(roles) + ")";
    }
}
