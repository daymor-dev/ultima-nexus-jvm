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

import java.util.List;
import java.util.Set;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActor;
import dev.daymor.ultimanexus.jvm.application.contract.security.SystemActors;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ReactiveSpringSystemActorRunner}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveSpringSystemActorRunnerTest {

    /** A person. */
    private static final String ALICE = "alice";

    /** The actor's principal name. */
    private static final String PRINCIPAL = "system:tagger";

    /** The actor's name. */
    private static final String TAGGER = "tagger";

    /** A role. */
    private static final String ADMIN = "ADMIN";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The policy the scope is resolved for. */
    private static final OwnershipPolicy POLICY = OwnershipPolicy.direct(OWNER, OWNER, List.of(ADMIN), true, "");

    /** The runner under test. */
    private final ReactiveSpringSystemActorRunner runner
        = new ReactiveSpringSystemActorRunner(SystemActors.of(List.of(new SystemActor(TAGGER, Set.of(ADMIN)))));

    /** Resolves the scope from the Reactor context. */
    private final ReactiveOwnershipScopeSource scopes = new ReactiveOwnershipScopeSource();

    @Test
    void shouldResolveTheActorScopeWhenTheWorkRunsAsIt() {

        final Flow.Publisher<OwnershipScope> work
            = runner.as(TAGGER, () -> ReactorFlow.toFlow(scopes.scopeFor(POLICY)));

        final OwnershipScope scope = Mono.from(ReactorFlow.toFlux(work)).block();

        assertThat(scope).isEqualTo(OwnershipScope.ownedAndSharedWritable(PRINCIPAL));
    }

    @Test
    void shouldResolveTheSystemActorScopeWhenTheWorkRunsAsIt() {

        final Flow.Publisher<OwnershipScope> work
            = runner.as(TAGGER, () -> ReactorFlow.toFlow(scopes.systemActorScope(POLICY)));

        final OwnershipScope scope = Mono.from(ReactorFlow.toFlux(work)).block();

        assertThat(scope).isEqualTo(OwnershipScope.ownedAndSharedWritable(PRINCIPAL));
    }

    @Test
    void shouldResolveNoActorScopeWhenNobodyActs() {

        assertThat(scopes.systemActorScope(POLICY).block()).isNull();
    }

    @Test
    void shouldResolveNoActorScopeWhenSomeoneIsSignedIn() {

        final TestingAuthenticationToken person = new TestingAuthenticationToken(ALICE, "pw", "ROLE_ADMIN");
        person.setAuthenticated(true);

        final OwnershipScope scope = scopes.systemActorScope(POLICY)
            .contextWrite(ReactiveSecurityContextHolder.withAuthentication(person))
            .block();

        assertThat(scope).isNull();
    }

    @Test
    void shouldResolveTheAnonymousScopeWhenTheWorkRunsOutsideTheRunner() {

        final OwnershipScope scope = scopes.scopeFor(POLICY).block();

        assertThat(scope).isEqualTo(POLICY.anonymousScope());
    }

    @Test
    void shouldFailTheSubscriptionWhenSomeoneIsTheActingPrincipal() {

        final TestingAuthenticationToken person = new TestingAuthenticationToken(ALICE, "pw", "ROLE_USER");
        person.setAuthenticated(true);
        final Mono<OwnershipScope> work
            = Mono.from(ReactorFlow.toFlux(runner.as(TAGGER, () -> ReactorFlow.toFlow(scopes.scopeFor(POLICY)))))
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(person));

        assertThatThrownBy(work::block).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("'alice' is signed in");
    }

    @Test
    void shouldRefuseAnUndeclaredActor() {

        assertThatThrownBy(() -> runner.as("root", () -> ReactorFlow.toFlow(Mono.<String>empty())))
            .isInstanceOf(IllegalArgumentException.class);
    }
}
