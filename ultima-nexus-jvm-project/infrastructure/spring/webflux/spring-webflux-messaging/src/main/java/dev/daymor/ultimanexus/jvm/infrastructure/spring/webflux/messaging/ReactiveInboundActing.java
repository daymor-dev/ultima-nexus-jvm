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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.messaging;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The context a reactive messaging command runs in: the message's tenant, the configured messaging principal and, for
 * an entity whose rows belong to a subject, the ownership scope that principal acts in.
 *
 * <p>
 * It is the single place the reactive dispatchers that act as a principal (patch and bulk, like the action
 * dispatcher) establish that context, so none of them can forget to release it. The message's tenant is bound with
 * {@link Flux#using}, the reactive equivalent of a try-with-resources block: the binding is acquired when the
 * per-message work is subscribed and released on its terminal signal - even on failure or cancellation - so a pooled
 * event-loop thread never carries one message's tenant into the next. The principal is written to the Reactor
 * context of the work's own subscription through the {@link ReactiveInboundPrincipalBinder}; an unconfigured
 * principal binds nothing and acts as an anonymous caller would. The scope is resolved once from the principal by the
 * generated binding and handed to every scope-taking port as an argument, because a message carries no signed-in user
 * and nothing ambient survives Reactor.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveInboundActing acting = new ReactiveInboundActing(tenantBinder, principalBinder, principal);
 *
 * Flux<Note> run = acting.run(message, () -> patchPort.applyPatchById(id, patch, applier, snapshot -> true));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveActionCommandDispatcher
 * @since  0.9.0
 */
public final class ReactiveInboundActing {

    /** The name of the tenant-binder argument rejected when {@code null}. */
    private static final String TENANT_BINDER_ARG = "tenantBinder";

    /** The name of the principal-binder argument rejected when {@code null}. */
    private static final String PRINCIPAL_BINDER_ARG = "principalBinder";

    /** The name of the principal argument rejected when {@code null}. */
    private static final String PRINCIPAL_ARG = "principal";

    /** Re-establishes the message's tenant for the command's duration. */
    private final InboundTenantBinder tenantBinder;

    /** Makes the configured principal the acting one for the command's subscription. */
    private final ReactiveInboundPrincipalBinder principalBinder;

    /** The principal the command acts as. */
    private final InboundPrincipal principal;

    /** The ownership scope the command acts in, or {@code null} for an entity whose rows belong to no subject. */
    private final @Nullable OwnershipScope ownershipScope;

    /**
     * Creates the acting context of an entity whose rows belong to no subject.
     *
     * @param tenantBinder    the binder re-establishing the message's tenant, never {@code null}.
     * @param principalBinder the binder making the principal the acting one, never {@code null}.
     * @param principal       the principal the command acts as, never {@code null}.
     */
    public ReactiveInboundActing(
        final InboundTenantBinder tenantBinder, final ReactiveInboundPrincipalBinder principalBinder,
        final InboundPrincipal principal) {

        this.tenantBinder = Objects.requireNonNull(tenantBinder, TENANT_BINDER_ARG);
        this.principalBinder = Objects.requireNonNull(principalBinder, PRINCIPAL_BINDER_ARG);
        this.principal = Objects.requireNonNull(principal, PRINCIPAL_ARG);
        this.ownershipScope = null;
    }

    /**
     * Creates the acting context of an owned entity, acting in the given ownership scope.
     *
     * @param tenantBinder    the binder re-establishing the message's tenant, never {@code null}.
     * @param principalBinder the binder making the principal the acting one, never {@code null}.
     * @param principal       the principal the command acts as, never {@code null}.
     * @param scope           the ownership scope the principal acts in, never {@code null}.
     */
    public ReactiveInboundActing(
        final InboundTenantBinder tenantBinder, final ReactiveInboundPrincipalBinder principalBinder,
        final InboundPrincipal principal, final OwnershipScope scope) {

        this.tenantBinder = Objects.requireNonNull(tenantBinder, TENANT_BINDER_ARG);
        this.principalBinder = Objects.requireNonNull(principalBinder, PRINCIPAL_BINDER_ARG);
        this.principal = Objects.requireNonNull(principal, PRINCIPAL_ARG);
        this.ownershipScope = Objects.requireNonNull(scope, "scope");
    }

    /**
     * Returns the ownership scope an owned entity's command acts in.
     *
     * @return the scope, or empty for an entity whose rows belong to no subject.
     */
    public Optional<OwnershipScope> scope() {

        return Optional.ofNullable(ownershipScope);
    }

    /**
     * Runs the work in the message's tenant, acting as the configured principal.
     *
     * <p>
     * The work supplier is invoked once the tenant is bound, so a mapping or validation failure inside it reaches the
     * returned {@code Flux} as an error signal after the binding is released, never as a thrown exception.
     * </p>
     *
     * @param  <T>     the element type the work publishes.
     * @param  message the inbound command whose tenant is restored, never {@code null}.
     * @param  work    the use-case call, never {@code null}.
     * @return         the work's elements, with the tenant bound for its subscription.
     */
    public <T> Flux<T> run(final EventMessage message, final Supplier<? extends Flow.Publisher<T>> work) {

        Objects.requireNonNull(message, "message");
        return run(message.tenant(), work);
    }

    /**
     * Runs a unit of work for a request that names its tenant outside an {@link EventMessage}, as the tenant and
     * principal of the command.
     *
     * @param  <T>    the element type the work publishes.
     * @param  tenant the tenant to bind for the work, or {@code null} for none.
     * @param  work   builds the publisher of the work, called once the tenant is bound.
     * @return        the work's elements, with the tenant and the principal in force while they are produced.
     */
    public <T> Flux<T> run(final @Nullable String tenant, final Supplier<? extends Flow.Publisher<T>> work) {

        Objects.requireNonNull(work, "work");

        return Flux.using(() -> tenantBinder.bind(tenant), binding -> acting(work), InboundTenantBinder.Scope::close)
            .contextWrite(InboundTenantContext.of(tenant));
    }

    private <T> Flux<T> acting(final Supplier<? extends Flow.Publisher<T>> work) {

        final Flow.Publisher<T> publisher = work.get();

        if (!principal.configured()) {

            return ReactorFlow.toFlux(publisher);
        }
        return ReactorFlow.toFlux(principalBinder.bind(principal, publisher));
    }
}
