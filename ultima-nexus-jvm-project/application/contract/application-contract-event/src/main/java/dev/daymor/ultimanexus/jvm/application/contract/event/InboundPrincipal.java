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

package dev.daymor.ultimanexus.jvm.application.contract.event;

import java.util.Set;

/**
 * The principal an inbound transport with no signed-in user acts as.
 *
 * <p>
 * Implemented by {@link CliPrincipal}, {@link MessagingPrincipal} and
 * {@link SchedulerPrincipal}, the principals a deployment configures for the
 * command line, for broker consumers and for scheduled tasks. {@link InboundPrincipalBinder} binds it into the security
 * context
 * the rest of the framework reads — the ownership scope included — so a
 * command or message writes the rows its principal owns and no others.
 * </p>
 *
 * {@snippet :
 *
 * InboundPrincipal operator = new CliPrincipal("payroll-operator", Set.of("PAYROLL"));
 *
 * boolean actingAsSomebody = operator.configured();
 * }
 *
 * @author Malcolm Rozé
 * @see    InboundPrincipalBinder
 * @since  0.9.0
 */
public interface InboundPrincipal {

    /** The name of the principal an inbound transport acts as when nobody configured one. */
    String ANONYMOUS_NAME = "anonymous";

    /**
     * The name the principal is known by.
     *
     * @return the principal's name.
     */
    String name();

    /**
     * The roles the principal holds.
     *
     * @return the principal's roles.
     */
    Set<String> roles();

    /**
     * Whether a deployment configured this principal, as opposed to the
     * role-less {@value #ANONYMOUS_NAME} one an unconfigured transport falls
     * back to.
     *
     * <p>
     * An unconfigured transport is nobody, so nothing is bound for it: the
     * ownership scope then resolves the way it does for an anonymous caller
     * rather than to a subject literally named {@value #ANONYMOUS_NAME}.
     * </p>
     *
     * @return {@code true} when the principal names somebody or holds a role.
     */
    default boolean configured() {

        return !roles().isEmpty() || !ANONYMOUS_NAME.equals(name());
    }
}
