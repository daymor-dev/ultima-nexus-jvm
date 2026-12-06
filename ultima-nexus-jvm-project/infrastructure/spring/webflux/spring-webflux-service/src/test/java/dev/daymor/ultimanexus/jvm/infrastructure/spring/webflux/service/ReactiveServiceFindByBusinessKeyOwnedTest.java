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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindByBusinessKeyOwned;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests pinning that the owned business-key lookup hands the caller's scope to its output port as an argument,
 * and that a call naming no caller reads as the acting system actor, or among the rows of no owner when none acts.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceFindByBusinessKeyOwnedTest {

    /** The key a caller looks up. */
    private static final String KEY = "SPRING-10";

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The scope a caller resolves, distinguishable from the closed one. */
    private static final OwnershipScope ALICE = OwnershipScope.ownedOnly("alice");

    /** The scope of the system actor. */
    private static final OwnershipScope JOB = OwnershipScope.ownedOnly("nightly-job");

    @Test
    void shouldLookTheKeyUpInTheScopeTheCallerNamed() {

        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();

        StepVerifier.create(ReactorFlow.toFlux(service(seen, Mono.empty()).findByBusinessKey(ALICE, KEY)))
            .expectNext(KEY)
            .verifyComplete();
        assertThat(seen).containsExactly(ALICE);
    }

    @Test
    void shouldLookTheKeyUpAsTheSystemActorWhenNoCallerIsNamed() {

        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();

        StepVerifier.create(ReactorFlow.toFlux(service(seen, Mono.just(JOB)).findByBusinessKey(KEY)))
            .expectNext(KEY)
            .verifyComplete();
        assertThat(seen).containsExactly(JOB);
    }

    @Test
    void shouldLookTheKeyUpAmongRowsOfNoOwnerWhenNobodyActs() {

        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();

        StepVerifier.create(ReactorFlow.toFlux(service(seen, Mono.empty()).findByBusinessKey(KEY)))
            .expectNext(KEY)
            .verifyComplete();
        assertThat(seen).hasSize(1);
        assertThat(seen.getFirst()).isNotSameAs(ALICE).isNotSameAs(JOB);
    }

    private static ReactiveServiceFindByBusinessKeyOwned<String, String> service(
        final List<OwnershipScope> seen, final Mono<OwnershipScope> actor) {

        final ReactiveOutputPortFindByBusinessKeyOwned<String, String> port = (scope, key) -> {

            seen.add(scope);
            return ReactorFlow.toFlow(Mono.just(key));
        };

        return new ReactiveServiceFindByBusinessKeyOwned<>() {

            @Override
            public
                ReactiveOutputPortFindByBusinessKeyOwned<String, String> getReactiveOutputPortFindByBusinessKeyOwned() {

                return port;
            }

            @Override
            public ReactiveScopeResolver getOwnershipScopeResolver() {

                return new ReactiveScopeResolver() {

                    @Override
                    public Mono<OwnershipScope> scopeFor(final OwnershipPolicy policy) {

                        return Mono.just(ALICE);
                    }

                    @Override
                    public Mono<OwnershipScope> systemActorScope(final OwnershipPolicy policy) {

                        return actor;
                    }
                };
            }

            @Override
            public OwnershipPolicy getOwnershipPolicy() {

                return OwnershipPolicy.direct(OWNER, OWNER, List.of(), true, "");
            }
        };
    }
}
