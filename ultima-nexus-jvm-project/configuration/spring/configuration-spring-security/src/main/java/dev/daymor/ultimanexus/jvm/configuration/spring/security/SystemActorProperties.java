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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;

import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActor;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActors;

/**
 * The system actors an application declares under
 * {@code ultima-nexus.security.system-actors}.
 *
 * <p>
 * Each key is an actor's name and its {@code roles} are the only roles a job
 * running as that actor holds. Nothing is declared by default, so an application
 * has no system actor until it asks for one.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.security.system-actors.tagger.roles = ADMIN
 * }
 *
 * @param  systemActors The declared actors by name.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.security")
public record SystemActorProperties(@Nullable Map<String, Actor> systemActors) {

    /**
     * Returns the declared actors as the registry the runners resolve names in.
     *
     * @return the registry
     */
    public SystemActors toRegistry() {

        if (systemActors == null) {

            return SystemActors.of(List.of());
        }
        return SystemActors.of(systemActors.entrySet()
            .stream()
            .map(entry -> new SystemActor(entry.getKey(), entry.getValue().roles()))
            .toList());
    }

    /**
     * One declared actor.
     *
     * @param roles The roles the actor holds.
     */
    public record Actor(@Nullable Set<String> roles) {

        /** Normalizes an unset role list to none. */
        public Actor {

            if (roles == null) {

                roles = Set.of();
            }
            roles = Collections.unmodifiableSet(new LinkedHashSet<>(roles));
        }
    }
}
