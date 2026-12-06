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

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventMessage;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.InboundTenantBinder;
import dev.daymor.ultimanexus.jvm.application.contract.event.MessagingPrincipal;
import dev.daymor.ultimanexus.jvm.application.contract.event.ReactiveInboundPrincipalBinder;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveInboundActing}, the tenant and principal context the patch and bulk dispatchers run
 * their use cases in.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveInboundActingTest {

    /** The subject the command acts as. */
    private static final String IMPORTER = "importer";

    /** The value the sample work publishes. */
    private static final String DONE = "done";

    /** What the probe reports when the context names no tenant. */
    private static final String NO_TENANT = "none";

    /** Sample tenant carried by the tenant-bearing message. */
    private static final String TENANT = "acme";

    /** The configured principal the command acts as. */
    private static final MessagingPrincipal ACTING = new MessagingPrincipal(IMPORTER, Set.of("COURIER"));

    @Test
    void shouldBindTenantWhileTheWorkRunsAndReleaseItOnCompletion() {

        final List<String> bound = new ArrayList<>();
        final AtomicInteger closed = new AtomicInteger();
        final InboundTenantBinder tenants = tenant -> {

            bound.add(tenant);
            return closed::incrementAndGet;
        };
        final ReactiveInboundActing acting
            = new ReactiveInboundActing(tenants, ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous());

        StepVerifier.create(acting.run(message(), () -> publisher(Mono.just(DONE)))).expectNext(DONE).verifyComplete();

        assertThat(bound).as("the message tenant is bound").containsExactly(TENANT);
        assertThat(closed).as("the binding is released on completion").hasValue(1);
    }

    @Test
    void shouldCarryTheMessageTenantInThePipelineContextWhileTheWorkRuns() {

        final ReactiveInboundActing acting = new ReactiveInboundActing(InboundTenantBinder.noop(),
            ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous());
        final Mono<String> seen = Mono.deferContextual(
            context -> Mono.just(String.valueOf(context.getOrDefault(TenantPropagation.CONTEXT_KEY, NO_TENANT))));

        StepVerifier.create(acting.run(message(), () -> ReactorFlow.toFlow(seen))).expectNext(TENANT).verifyComplete();
    }

    @Test
    void shouldNotLeakEnclosingTenantIntoMessageNamingNone() {

        final ReactiveInboundActing acting = new ReactiveInboundActing(InboundTenantBinder.noop(),
            ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous());
        final Mono<String> seen = Mono.deferContextual(
            context -> Mono.just(String.valueOf(context.getOrDefault(TenantPropagation.CONTEXT_KEY, NO_TENANT))));
        final EventMessage untenanted = message(null);

        StepVerifier
            .create(acting.run(untenanted, () -> ReactorFlow.toFlow(seen))
                .contextWrite(context -> context.put(TenantPropagation.CONTEXT_KEY, "enclosing")))
            .expectNext(NO_TENANT)
            .verifyComplete();
    }

    @Test
    void shouldReleaseTenantWhenTheWorkFails() {

        final AtomicInteger closed = new AtomicInteger();
        final InboundTenantBinder tenants = tenant -> closed::incrementAndGet;
        final ReactiveInboundActing acting
            = new ReactiveInboundActing(tenants, ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous());

        StepVerifier
            .create(acting.run(message(), () -> publisher(Mono.<String>error(new IllegalStateException("boom")))))
            .expectError(IllegalStateException.class)
            .verify();

        assertThat(closed).as("the binding is released on failure").hasValue(1);
    }

    @Test
    void shouldReleaseTenantAndSurfaceTheFailureWhenTheSupplierThrows() {

        final AtomicInteger closed = new AtomicInteger();
        final InboundTenantBinder tenants = tenant -> closed::incrementAndGet;
        final ReactiveInboundActing acting
            = new ReactiveInboundActing(tenants, ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous());

        StepVerifier.create(acting.<String>run(message(), () -> {

            throw new IllegalArgumentException("bad payload");
        })).expectError(IllegalArgumentException.class).verify();

        assertThat(closed).as("the binding is released when the mapping fails").hasValue(1);
    }

    @Test
    void shouldNotCallTheSupplierUntilSubscribed() {

        final AtomicInteger called = new AtomicInteger();
        final ReactiveInboundActing acting = new ReactiveInboundActing(InboundTenantBinder.noop(),
            ReactiveInboundPrincipalBinder.noop(), MessagingPrincipal.anonymous());

        acting.run(message(), () -> {

            called.incrementAndGet();
            return publisher(Mono.just("x"));
        });

        assertThat(called).as("nothing runs before subscription").hasValue(0);
    }

    @Test
    void shouldRunTheWorkAsTheConfiguredPrincipal() {

        final List<InboundPrincipal> principals = new ArrayList<>();
        final ReactiveInboundPrincipalBinder binder = new ReactiveInboundPrincipalBinder() {

            @Override
            public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

                principals.add(principal);
                return work;
            }
        };
        final ReactiveInboundActing acting = new ReactiveInboundActing(InboundTenantBinder.noop(), binder, ACTING);

        StepVerifier.create(acting.run(message(), () -> publisher(Mono.just("x")))).expectNext("x").verifyComplete();

        assertThat(principals).as("the command acts as the configured principal").containsExactly(ACTING);
    }

    @Test
    void shouldNotBindAnUnconfiguredPrincipal() {

        final List<InboundPrincipal> principals = new ArrayList<>();
        final ReactiveInboundPrincipalBinder binder = new ReactiveInboundPrincipalBinder() {

            @Override
            public <T> Flow.Publisher<T> bind(final InboundPrincipal principal, final Flow.Publisher<T> work) {

                principals.add(principal);
                return work;
            }
        };
        final ReactiveInboundActing acting
            = new ReactiveInboundActing(InboundTenantBinder.noop(), binder, MessagingPrincipal.anonymous());

        StepVerifier.create(acting.run(message(), () -> publisher(Mono.just("x")))).expectNext("x").verifyComplete();

        assertThat(principals).as("an unconfigured principal binds nothing").isEmpty();
    }

    @Test
    void shouldCarryTheOwnershipScopeOnlyWhenGiven() {

        final OwnershipScope scope = OwnershipScope.ownedOnly(IMPORTER);

        assertThat(
            new ReactiveInboundActing(InboundTenantBinder.noop(), ReactiveInboundPrincipalBinder.noop(), ACTING, scope)
                .scope())
            .contains(scope);
        assertThat(new ReactiveInboundActing(InboundTenantBinder.noop(), ReactiveInboundPrincipalBinder.noop(), ACTING)
            .scope()).isEmpty();
    }

    private static <T> Flow.Publisher<T> publisher(final Mono<T> mono) {

        return JdkFlowAdapter.publisherToFlowPublisher(mono);
    }

    private static EventMessage message() {

        return message(TENANT);
    }

    private static EventMessage message(final @Nullable String tenant) {

        return new EventMessage(EventType.UPDATED, "NoteEntity", "1", "payload", Instant.parse("2026-02-03T10:15:30Z"),
            tenant);
    }
}
