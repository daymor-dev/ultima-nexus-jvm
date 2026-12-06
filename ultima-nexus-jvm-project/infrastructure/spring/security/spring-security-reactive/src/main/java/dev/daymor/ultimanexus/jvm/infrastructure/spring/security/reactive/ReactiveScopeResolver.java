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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;

/**
 * Resolves a caller's row scope without leaving the Reactor chain.
 *
 * <p>
 * A Reactor-typed seam, deliberately, and the reason is the whole difficulty of this
 * capability. The vendor-neutral contract hands back a
 * {@code java.util.concurrent.Flow.Publisher}, and a subscriber that reaches it through
 * anything but Reactor reads no Reactor context at all, and so resolves the anonymous
 * scope. The caller would then be narrowed to
 * {@code owner IS NULL} and shown nothing of their own, with no error.
 * </p>
 *
 * <p>
 * So the resolution has to stay on the Reactor side from the request all the way to the
 * answer, which means the transport layer needs a Reactor-typed port even though the
 * layers below it must not have one. That is not a leak of Reactor into the application
 * layer: this interface lives in the WebFlux transport module, whose whole job is Reactor.
 * </p>
 *
 * {@snippet :
 *
 * Mono<OwnershipScope> scope = scopeResolver.scopeFor(policy);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveOwnershipScopeSource
 * @since  0.9.0
 */
public interface ReactiveScopeResolver {

    /**
     * Resolves the current caller's scope on the entity carrying the given policy.
     *
     * @param  policy what the entity declared; must not be {@code null}.
     * @return        the scope, resolved per subscription, emitting the closed or shared
     *                scope when no caller can be established.
     */
    Mono<OwnershipScope> scopeFor(OwnershipPolicy policy);

    /**
     * Resolves the scope of the acting system actor, if one acts.
     *
     * <p>
     * Empty unless the subscription runs inside {@code ReactiveSystemActorRunner}, so
     * a person's calls and calls with nobody acting are not affected.
     * </p>
     *
     * @param  policy the entity's ownership policy
     * @return        the actor's scope, or empty when no system actor acts
     */
    default Mono<OwnershipScope> systemActorScope(final OwnershipPolicy policy) {

        return Mono.empty();
    }
}
