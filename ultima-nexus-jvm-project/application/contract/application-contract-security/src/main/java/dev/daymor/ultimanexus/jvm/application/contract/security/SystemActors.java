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

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * The system actors an application declared.
 *
 * <p>
 * Only a declared actor can be run as: asking for any other name fails, so a job
 * cannot invent a role set. An application that declares none has no system
 * actor at all.
 * </p>
 *
 * {@snippet :
 *
 * SystemActors actors = SystemActors.of(List.of(new SystemActor("tagger", Set.of("ADMIN"))));
 *
 * SystemActor tagger = actors.require("tagger");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SystemActors {

    /** The start of every message naming an actor. */
    private static final String ACTOR = "System actor '";

    /** The declared actors by name. */
    private final Map<String, SystemActor> byName;

    private SystemActors(final Map<String, SystemActor> byName) {

        this.byName = Collections.unmodifiableMap(byName);
    }

    /**
     * Returns the registry of the given actors.
     *
     * @param  actors the declared actors
     * @return        the registry
     */
    public static SystemActors of(final Collection<SystemActor> actors) {

        Objects.requireNonNull(actors, "actors");
        final Map<String, SystemActor> byName = new LinkedHashMap<>();

        for (final SystemActor actor: actors) {

            if (byName.putIfAbsent(actor.name(), actor) != null) {

                throw new IllegalArgumentException(ACTOR + actor.name() + "' is declared twice.");
            }
        }
        return new SystemActors(byName);
    }

    /**
     * Returns the declared actor of the given name.
     *
     * @param  name the actor's name
     * @return      the actor
     */
    public SystemActor require(final String name) {

        Objects.requireNonNull(name, "name");
        final SystemActor actor = byName.get(name);

        if (actor == null) {

            throw new IllegalArgumentException(ACTOR
                + name
                + "' is not declared; declared actors: "
                + byName.keySet()
                + ". Declare it under ultima-nexus.security.system-actors.");
        }
        return actor;
    }
}
