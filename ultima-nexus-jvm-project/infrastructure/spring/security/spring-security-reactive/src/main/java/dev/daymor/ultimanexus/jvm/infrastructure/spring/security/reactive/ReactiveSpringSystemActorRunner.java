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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveSystemActorRunner;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActor;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActors;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.AuthenticationPrincipals;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.SystemActorAuthentication;

/**
 * {@link ReactiveSystemActorRunner} over the Reactor context.
 *
 * <p>
 * The actor's {@link SystemActorAuthentication} is written to the Reactor context
 * of the work's own subscription, where the reactive accessor and the generated
 * services' scope resolver read the acting principal, so it needs no thread-bound
 * state and cannot leak to another subscription. The publisher fails with an
 * {@link IllegalStateException} when a person is already the acting principal of
 * the subscription. The entry is logged on {@value SystemActor#AUDIT_LOGGER}.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveSystemActorRunner runner
 *     = new ReactiveSpringSystemActorRunner(SystemActors.of(List.of(new SystemActor("tagger", Set.of("ADMIN")))));
 *
 * Flow.Publisher<Tag> saved = runner.as("tagger", () -> tagService.save(new Tag(null, "rock", null)));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class ReactiveSpringSystemActorRunner implements ReactiveSystemActorRunner {

    /** The audit logger. */
    private static final Logger AUDIT = LoggerFactory.getLogger(SystemActor.AUDIT_LOGGER);

    /** The declared actors. */
    private final SystemActors actors;

    /**
     * Creates a runner over the declared actors.
     *
     * @param actors the declared actors
     */
    public ReactiveSpringSystemActorRunner(final SystemActors actors) {

        this.actors = Objects.requireNonNull(actors, "actors");
    }

    @Override
    public <T> Flow.Publisher<T> as(final String actorName, final Supplier<? extends Flow.Publisher<T>> work) {

        Objects.requireNonNull(work, "work");
        final SystemActor actor = actors.require(actorName);
        final Flux<T> acting = Flux.defer(() -> {

            if (AUDIT.isInfoEnabled()) {

                AUDIT.info("Acting as system actor '{}' with roles {}", actor.name(), actor.roles());
            }
            return ReactorFlow.<T>toFlux(work.get());
        })
            .doOnError(failure -> logFailure(actor, failure))
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(SystemActorAuthentication.of(actor)));

        return ReactorFlow.toFlow(ReactiveSecurityContextHolder.getContext()
            .map(context -> Optional.ofNullable(context.getAuthentication()))
            .defaultIfEmpty(Optional.empty())
            .flatMapMany(current -> {

                refuseOverPerson(current, actor);
                return acting;
            }));
    }

    private static void logFailure(final SystemActor actor, final Throwable failure) {

        if (AUDIT.isWarnEnabled()) {

            AUDIT.warn("Work as system actor '{}' failed: {}", actor.name(), failure.toString());
        }
    }

    private static void refuseOverPerson(final Optional<Authentication> current, final SystemActor actor) {

        if (current.isEmpty() || current.get() instanceof SystemActorAuthentication) {

            return;
        }

        if (AuthenticationPrincipals.toPrincipal(current.get()).isPresent()) {

            throw new IllegalStateException("Cannot act as system actor '"
                + actor.name()
                + "' while '"
                + current.get().getName()
                + "' is signed in; system actors are for background work.");
        }
    }
}
