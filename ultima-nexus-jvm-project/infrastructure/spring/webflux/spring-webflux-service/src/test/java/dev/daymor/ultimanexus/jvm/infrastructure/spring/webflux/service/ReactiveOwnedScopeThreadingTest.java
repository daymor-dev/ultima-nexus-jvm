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
import java.util.concurrent.Flow;

import org.junit.jupiter.api.Test;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.scheduler.Schedulers;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Order;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveOwnershipScopeSource;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests pinning that an owned service hands the caller's scope to its output port as an
 * argument.
 *
 * <p>
 * These exist because six ambient carriers passed a test like this while failing in a running
 * application: a thread local set by the transport is not visible to the port, whose publisher is
 * subscribed by the database client's own pipeline on another thread. Each test therefore
 * subscribes on a <em>different</em> scheduler than the one that supplied the scope, which is the
 * condition every ambient mechanism failed.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveOwnedScopeThreadingTest {

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The scope a caller resolves, distinguishable from the closed one. */
    private static final OwnershipScope ALICE = OwnershipScope.ownedOnly("alice");

    /** A second caller, so one cannot be mistaken for the other. */
    private static final OwnershipScope BOB = OwnershipScope.ownedOnly("bob");

    private static FindAllQuery<Row> anyQuery() {

        return FindAllQuery.of(new OffsetPageRequest(1, 1, false), Order.unsorted());
    }

    private static ReactiveServiceFindAllOwned<Integer, Row> serviceRecording(final List<OwnershipScope> seen) {

        final ReactiveOutputPortFindAllOwned<Integer, Row> port = new ReactiveOutputPortFindAllOwned<>() {

            @Override
            public Flow.Publisher<Row> findAll(
                final OwnershipScope scope, final FilterRequest filter, final FindAllQuery<Row> query) {

                // Recorded at SUBSCRIPTION and on the subscribing thread, which is where every
                // ambient carrier was measured to read the closed scope instead.
                return JdkFlowAdapter.publisherToFlowPublisher(Flux.defer(() -> {

                    seen.add(scope);
                    return Flux.just(new Row(1));
                }).subscribeOn(Schedulers.parallel()));
            }
        };

        return new ReactiveServiceFindAllOwned<>() {

            @Override
            public ReactiveOutputPortFindAllOwned<Integer, Row> getReactiveOutputPortFindAllOwned() {

                return port;
            }

            @Override
            public ReactiveScopeResolver getOwnershipScopeResolver() {

                return new ReactiveOwnershipScopeSource();
            }

            @Override
            public OwnershipPolicy getOwnershipPolicy() {

                return OwnershipPolicy.direct(OWNER, OWNER, List.of(), true, "");
            }
        };
    }

    @Test
    void shouldPassTheCallersScopeToThePortWhenSubscribedOnAnotherThread() {

        // Arrange
        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();
        final ReactiveServiceFindAllOwned<Integer, Row> service = serviceRecording(seen);

        // Act
        JdkFlowAdapter.flowPublisherToFlux(service.findAll(ALICE, FilterRequest.empty(), anyQuery()))
            .subscribeOn(Schedulers.boundedElastic())
            .blockLast();

        // Assert
        assertThat(seen).as("the port must receive the caller's scope, not the closed one").containsExactly(ALICE);
    }

    @Test
    void shouldKeepConcurrentCallersScopesApart() {

        // Arrange
        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();
        final ReactiveServiceFindAllOwned<Integer, Row> service = serviceRecording(seen);

        // Act
        Flux.merge(
            JdkFlowAdapter.flowPublisherToFlux(service.findAll(ALICE, FilterRequest.empty(), anyQuery()))
                .subscribeOn(Schedulers.parallel()),
            JdkFlowAdapter.flowPublisherToFlux(service.findAll(BOB, FilterRequest.empty(), anyQuery()))
                .subscribeOn(Schedulers.parallel()))
            .blockLast();

        // Assert
        assertThat(seen).as("two callers must not inherit each other's scope").containsExactlyInAnyOrder(ALICE, BOB);
    }

    @Test
    void shouldDenyRatherThanWidenWhenTheUnscopedOverloadIsCalled() {

        // Arrange
        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();
        final ReactiveServiceFindAllOwned<Integer, Row> service = serviceRecording(seen);

        // Act
        JdkFlowAdapter.flowPublisherToFlux(service.findAll(FilterRequest.empty(), anyQuery())).blockLast();

        // Assert
        assertThat(seen).as("a call site that passes no scope must deny, never widen to every row")
            .containsExactly(OwnershipScope.closed());
    }

    private record Row(Integer id) implements Identifiable<Integer> {

        @Override
        public Integer getId() {

            return id;
        }
    }
}
