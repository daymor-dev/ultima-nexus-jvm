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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.function.Function;
import java.util.function.Supplier;

import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;

/**
 * Lets the unscoped operations of a generated reactive service honour a system actor.
 *
 * <p>
 * A reactive service for an owned entity takes the caller's scope as an argument, and
 * the unscoped operations (such as {@code save(model)} or {@code findById(id)}) stand
 * for no caller. A background job has no caller, so it runs as a declared system
 * actor; inside that actor's subscription the unscoped operations of an owned service
 * resolve the actor's own scope instead and delegate to the scope-taking operation,
 * with the actor's roles, owner and shared-write rules. Everywhere else, including a
 * person signed in, they behave exactly as without this interface.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<NoteEntity> saved = noteService.save(note);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface ReactiveServiceActingScope {

    /**
     * Returns the resolver of the caller's scope.
     *
     * @return the resolver
     */
    ReactiveScopeResolver getOwnershipScopeResolver();

    /**
     * Returns the ownership policy of the entity.
     *
     * @return the policy
     */
    OwnershipPolicy getOwnershipPolicy();

    /**
     * Runs the scoped operation as the acting system actor, or the unscoped one when
     * none acts.
     *
     * @param  <T>       the element type
     * @param  scoped    the operation taking the actor's scope
     * @param  otherwise the operation to run when no system actor acts
     * @return           the publisher of whichever ran
     */
    default <T> Flow.Publisher<T> asActor(
        final Function<OwnershipScope, ? extends Flow.Publisher<T>> scoped,
        final Supplier<? extends Flow.Publisher<T>> otherwise) {

        return ReactorFlow.toFlow(getOwnershipScopeResolver().systemActorScope(getOwnershipPolicy())
            .map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMapMany(actor -> {

                if (actor.isPresent()) {

                    return ReactorFlow.<T>toFlux(scoped.apply(actor.get()));
                }
                return Flux.from(ReactorFlow.<T>toFlux(otherwise.get()));
            }));
    }
}
