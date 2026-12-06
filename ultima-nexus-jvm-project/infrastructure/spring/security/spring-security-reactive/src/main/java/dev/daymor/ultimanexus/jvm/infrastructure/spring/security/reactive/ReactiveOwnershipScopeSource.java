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

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveGrantLookup;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActor;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.AuthenticationPrincipals;

/**
 * Resolves a row-ownership scope from the subscription's Reactor context.
 *
 * <p>
 * On a reactive stack there is no thread from which the caller can be read. Measured on
 * a WebFlux request: the controller handler body, the generated service body and the
 * generated adapter body all run on {@code reactor-tcp-epoll-*}, and
 * {@code SecurityContextHolder} is empty on all three. The caller is on the
 * subscription's context, reachable only from inside a Reactor operator — which is why
 * this returns a publisher rather than a value.
 * </p>
 *
 * <p>
 * What the caller then does with the emitted scope is the other half of the fix: it is
 * passed to the output port <em>as an argument</em>. Resolving it further down instead
 * fails, because the port boundary hands the publisher to the database client's own
 * pipeline, which carries no context at all.
 * </p>
 *
 * <p>
 * An unresolvable caller emits the shared rows when the policy publishes them and
 * nothing otherwise — never an unrestricted scope. A request whose principal could not
 * be read must not be served more than an anonymous one.
 * </p>
 *
 * {@snippet :
 *
 * Mono<OwnershipScope> scope = new ReactiveOwnershipScopeSource().scopeFor(policy);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveScopeResolver
 * @since  0.9.0
 */
public class ReactiveOwnershipScopeSource implements ReactiveScopeResolver {

    /** The name of the policy argument. */
    private static final String POLICY = "policy";

    /** Where the grant lookup comes from, asked when a policy declares read grants. */
    private final Supplier<@Nullable ReactiveGrantLookup> grantLookup;

    /** Creates a source for applications whose entities declare no read grants. */
    public ReactiveOwnershipScopeSource() {

        this(() -> null);
    }

    /**
     * Creates a source that resolves the rows other subjects granted the caller.
     *
     * @param lookup supplies the lookup, or {@code null} when the store has none.
     */
    public ReactiveOwnershipScopeSource(final Supplier<@Nullable ReactiveGrantLookup> lookup) {

        this.grantLookup = Objects.requireNonNull(lookup, "lookup");
    }

    /**
     * The scope as a {@link Mono}, for a caller composing inside the request's own chain.
     *
     * <p>
     * The neutral contract hands back a {@code Flow.Publisher}, and a subscriber that reaches
     * it through anything but Reactor reads no Reactor context and resolves anonymous. A
     * transport composing with Reactor therefore takes this method instead, keeping the whole
     * resolution on the Reactor side of the boundary whatever converts it.
     * </p>
     *
     * @param  policy what the entity declared; must not be {@code null}.
     * @return        the scope, resolved per subscription.
     */
    @Override
    public Mono<OwnershipScope> scopeFor(final OwnershipPolicy policy) {

        Objects.requireNonNull(policy, POLICY);

        return ReactiveSecurityContextHolder.getContext()
            .map(context -> AuthenticationPrincipals.toPrincipal(context.getAuthentication()))
            .filter(Optional::isPresent)
            .map(Optional::get)
            .flatMap(
                principal -> granted(policy, principal.name(), policy.scopeFor(principal.name(), principal.roles())))
            .defaultIfEmpty(policy.anonymousScope());
    }

    // Asked on every request rather than cached: a revoked grant, or one moved out of the status it
    // holds in, must stop opening the row on the very next call.
    private
        Mono<OwnershipScope> granted(final OwnershipPolicy policy, final Object subject, final OwnershipScope scope) {

        if (!policy.hasGrants()) {

            return Mono.just(scope);
        }
        final ReactiveGrantLookup lookup = grantLookup.get();

        if (lookup == null) {

            return Mono.error(new IllegalStateException("The entity declares @OwnedBy(readableVia = ...) but no "
                + "ReactiveGrantLookup is available: the read grants cannot be resolved, and serving the caller "
                + "without them would hide rows they were granted"));
        }

        return Flux.fromIterable(policy.grants())
            .concatMap(grant -> ReactorFlow.<Object>toFlux(lookup.grantedTargets(grant, subject)))
            .distinct()
            .collectList()
            .map(ids -> scope.withGranted(List.<Object>copyOf(ids)));
    }

    @Override
    public Mono<OwnershipScope> systemActorScope(final OwnershipPolicy policy) {

        Objects.requireNonNull(policy, POLICY);

        return ReactiveSecurityContextHolder.getContext()
            .map(context -> AuthenticationPrincipals.toPrincipal(context.getAuthentication()))
            .filter(Optional::isPresent)
            .map(Optional::get)
            .filter(principal -> Boolean.TRUE.equals(principal.claims().get(SystemActor.CLAIM)))
            .map(principal -> policy.scopeFor(principal.name(), principal.roles()));
    }
}
