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
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActor;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActorRunner;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActors;

/**
 * {@link SystemActorRunner} over Spring Security's thread-bound
 * {@link SecurityContextHolder}.
 *
 * <p>
 * The actor's {@link SystemActorAuthentication} is bound to the calling thread for
 * the duration of the work and the previous context is restored afterwards, also
 * when the work throws. The work must stay on the calling thread: a thread it hands
 * off to does not inherit the binding. The entry is logged on
 * {@value SystemActor#AUDIT_LOGGER} and the actor's principal name is set as the
 * {@code system.actor} MDC entry meanwhile.
 * </p>
 *
 * {@snippet :
 *
 * SystemActorRunner runner
 *     = new SpringSystemActorRunner(SystemActors.of(List.of(new SystemActor("tagger", Set.of("ADMIN")))));
 *
 * runner.run("tagger", () -> tagService.save(new Tag(null, "rock", null)));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class SpringSystemActorRunner implements SystemActorRunner {

    /** The MDC key holding the acting principal's name during the work. */
    public static final String MDC_KEY = "system.actor";

    /** The audit logger. */
    private static final Logger AUDIT = LoggerFactory.getLogger(SystemActor.AUDIT_LOGGER);

    /** The declared actors. */
    private final SystemActors actors;

    /**
     * Creates a runner over the declared actors.
     *
     * @param actors the declared actors
     */
    public SpringSystemActorRunner(final SystemActors actors) {

        this.actors = Objects.requireNonNull(actors, "actors");
    }

    @Override
    public <T> T call(final String actorName, final Supplier<T> work) {

        Objects.requireNonNull(work, "work");
        final SystemActor actor = actors.require(actorName);
        final SecurityContext previous = SecurityContextHolder.getContext();
        refuseOverPerson(previous.getAuthentication(), actor);

        final SecurityContext acting = SecurityContextHolder.createEmptyContext();
        acting.setAuthentication(SystemActorAuthentication.of(actor));
        SecurityContextHolder.setContext(acting);
        final String previousMdc = MDC.get(MDC_KEY);
        MDC.put(MDC_KEY, actor.principalName());

        boolean completed = false;

        try {

            if (AUDIT.isInfoEnabled()) {

                AUDIT.info("Acting as system actor '{}' with roles {}", actor.name(), actor.roles());
            }
            final T result = work.get();
            completed = true;
            return result;
        } finally {

            if (!completed && AUDIT.isWarnEnabled()) {

                AUDIT.warn("Work as system actor '{}' ended with a failure", actor.name());
            }
            SecurityContextHolder.setContext(previous);
            restoreMdc(previousMdc);
        }
    }

    private static void refuseOverPerson(final @Nullable Authentication current, final SystemActor actor) {

        if (current == null || current instanceof SystemActorAuthentication) {

            return;
        }

        if (AuthenticationPrincipals.toPrincipal(current).isPresent()) {

            throw new IllegalStateException("Cannot act as system actor '"
                + actor.name()
                + "' while '"
                + current.getName()
                + "' is signed in on this thread; system actors are for background work.");
        }
    }

    private static void restoreMdc(final @Nullable String previous) {

        if (previous == null) {

            MDC.remove(MDC_KEY);
        } else {

            MDC.put(MDC_KEY, previous);
        }
    }
}
