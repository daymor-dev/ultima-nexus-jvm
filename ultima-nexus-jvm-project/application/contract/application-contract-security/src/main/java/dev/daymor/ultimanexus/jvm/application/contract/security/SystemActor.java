/*
 * Copyright (C) 2026 daymor.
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

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * A declared non-human actor: a name and the roles it holds.
 *
 * <p>
 * A background job has no signed-in caller, so a generated service has nobody to
 * check roles or stamp ownership for. A system actor stands in: the application
 * declares it up front, with every role it may use, and a job handler then runs a
 * generated service as that actor through {@link SystemActorRunner} or
 * {@link ReactiveSystemActorRunner}. The service applies its validation,
 * events, role checks and ownership rules exactly as for a person holding those
 * roles.
 * </p>
 *
 * <p>
 * The acting {@link Principal} is named {@link #principalName()}, the actor's name
 * behind the {@value #PRINCIPAL_PREFIX} prefix. A person's login can therefore never
 * collide with an actor, and rows and history entries written by the actor are
 * attributable to it. The principal also carries the {@link #CLAIM} claim, so code
 * can tell an actor from a person.
 * </p>
 *
 * {@snippet :
 *
 * SystemActor tagger = new SystemActor("tagger", Set.of("ADMIN"));
 *
 * tagger.principalName(); // "system:tagger"
 * }
 *
 * @param  name  The actor's name: letters, digits, dot, underscore and hyphen.
 * @param  roles The roles the actor holds; never empty.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public record SystemActor(String name, Set<String> roles) {

    /** The prefix of the acting principal's name. */
    public static final String PRINCIPAL_PREFIX = "system:";

    /** The principal claim that marks a system actor. */
    public static final String CLAIM = "ultima-nexus.system-actor";

    /** The name of the logger every system actor entry is audited on. */
    public static final String AUDIT_LOGGER = "dev.daymor.ultimanexus.jvm.audit.system-actor";

    /** What a valid actor name looks like. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._-]+");

    /**
     * Validates the actor.
     *
     * @param name  The actor's name.
     * @param roles The actor's roles.
     */
    public SystemActor {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(roles, "roles");

        if (!NAME.matcher(name).matches()) {

            throw new IllegalArgumentException(
                "A system actor name holds letters, digits, '.', '_' and '-' only, but was '" + name + "'.");
        }
        roles = Collections.unmodifiableSet(new LinkedHashSet<>(roles));

        if (roles.isEmpty()) {

            throw new IllegalArgumentException("System actor '" + name + "' must declare at least one role.");
        }
    }

    /**
     * Returns the name of the principal this actor acts as.
     *
     * @return {@value #PRINCIPAL_PREFIX} followed by the actor's name
     */
    public String principalName() {

        return PRINCIPAL_PREFIX + name;
    }
}
