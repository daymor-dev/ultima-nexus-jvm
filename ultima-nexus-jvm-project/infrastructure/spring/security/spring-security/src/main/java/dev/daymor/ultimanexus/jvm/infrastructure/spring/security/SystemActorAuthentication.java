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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security;

import java.util.Objects;

import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActor;

/**
 * The authentication a {@link SystemActor} acts under.
 *
 * <p>
 * It is created only by the system actor runners, in process, from a declared
 * actor. No filter, token converter or login path builds one, so a request cannot
 * present it. Roles are granted with the {@code ROLE_} prefix, the same shape a
 * person's authorities have, so role checks and ownership scopes treat the actor
 * like any other principal.
 * </p>
 *
 * {@snippet :
 *
 * Authentication authentication = SystemActorAuthentication.of(new SystemActor("tagger", Set.of("ADMIN")));
 *
 * authentication.getName(); // "system:tagger"
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SystemActorAuthentication extends AbstractAuthenticationToken {

    /** Serialization version. */
    private static final long serialVersionUID = 1L;

    /** Spring's authority prefix for roles. */
    private static final String ROLE_PREFIX = "ROLE_";

    /** The acting principal's name. */
    private final String principalName;

    private SystemActorAuthentication(final SystemActor actor) {

        super(actor.roles().stream().map(role -> new SimpleGrantedAuthority(ROLE_PREFIX + role)).toList());
        this.principalName = actor.principalName();
        setAuthenticated(true);
    }

    /**
     * Returns the authentication of the given actor.
     *
     * @param  actor the declared actor
     * @return       the authentication
     */
    public static SystemActorAuthentication of(final SystemActor actor) {

        return new SystemActorAuthentication(Objects.requireNonNull(actor, "actor"));
    }

    @Override
    public Object getCredentials() {

        return "";
    }

    @Override
    public Object getPrincipal() {

        return principalName;
    }

    @Override
    public String getName() {

        return principalName;
    }
}
