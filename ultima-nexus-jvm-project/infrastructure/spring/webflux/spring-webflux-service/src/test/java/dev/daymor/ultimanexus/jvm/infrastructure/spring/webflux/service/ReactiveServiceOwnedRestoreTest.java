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
import java.util.concurrent.atomic.AtomicInteger;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.ReactiveTransaction;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortFindAllDeletedOwned;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortRestoreByIdOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveOwnershipScopeSource;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.security.reactive.ReactiveScopeResolver;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests pinning that the owned restore and trash services hand the caller's scope to their output port as an
 * argument, in the caller's writable shape, and never fall back to an unscoped call that would skip the owner.
 *
 * <p>
 * Each test subscribes on a different scheduler than the one that supplied the scope, the condition every ambient
 * carrier failed, and a test that dropped the scope would see the closed one - or, worse, a widened one - instead of
 * the caller's.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveServiceOwnedRestoreTest {

    /** The owner property. */
    private static final String OWNER = "owner";

    /** The row a caller restores. */
    private static final Integer ID = 7;

    /** The scope a caller resolves, distinguishable from the closed one. */
    private static final OwnershipScope ALICE = OwnershipScope.ownedOnly("alice");

    /** A second caller, so one cannot be mistaken for the other. */
    private static final OwnershipScope BOB = OwnershipScope.ownedOnly("bob");

    @Test
    void shouldRestoreInTheCallersWritableScopeInsideTheWriteTransaction() {

        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();
        final CountingManager manager = new CountingManager();
        final ReactiveServiceRestoreByIdOwned<Integer> service = restoreService(seen, manager, false);
        final OwnershipScope readableShared = ALICE.withPublished();

        StepVerifier
            .create(ReactorFlow.toMono(service.restoreById(readableShared, ID)).subscribeOn(Schedulers.parallel()))
            .verifyComplete();

        assertThat(seen).as("the port receives the caller's scope with the read-only access dropped")
            .containsExactly(readableShared.writable());
        assertThat(manager.commits).as("the restore ran in a transaction that committed once").hasValue(1);
    }

    @Test
    void shouldKeepConcurrentCallersApartWhenRestoring() {

        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();
        final ReactiveServiceRestoreByIdOwned<Integer> service = restoreService(seen, new CountingManager(), false);

        Flux.merge(ReactorFlow.toMono(service.restoreById(ALICE, ID)).subscribeOn(Schedulers.parallel()),
            ReactorFlow.toMono(service.restoreById(BOB, ID)).subscribeOn(Schedulers.parallel())).blockLast();

        assertThat(seen).as("two callers must not inherit each other's scope")
            .containsExactlyInAnyOrder(ALICE.writable(), BOB.writable());
    }

    @Test
    void shouldDenyRatherThanWidenWhenTheUnscopedRestoreIsCalled() {

        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();
        final ReactiveServiceRestoreByIdOwned<Integer> service = restoreService(seen, new CountingManager(), false);

        StepVerifier.create(ReactorFlow.toMono(service.restoreById(ID))).verifyComplete();

        assertThat(seen).as("a call site that passes no scope acts in the closed scope, never every row")
            .containsExactly(OwnershipScope.closed());
    }

    @Test
    void shouldSignalNotFoundOutsideTheScopeAndCommitNothing() {

        final CountingManager manager = new CountingManager();
        final ReactiveServiceRestoreByIdOwned<Integer> service
            = restoreService(new CopyOnWriteArrayList<>(), manager, true);

        StepVerifier.create(ReactorFlow.toMono(service.restoreById(BOB, ID)))
            .expectError(NotFoundException.class)
            .verify();

        assertThat(manager.commits).as("a restore that matched nothing commits nothing").hasValue(0);
    }

    @Test
    void shouldListTheTrashInTheCallersWritableScope() {

        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();
        final ReactiveServiceFindAllDeletedOwned<Integer, Row> service = trashService(seen);

        Flux.from(JdkFlowAdapter.flowPublisherToFlux(service.findAllDeleted(ALICE.withPublished())))
            .subscribeOn(Schedulers.boundedElastic())
            .blockLast();

        assertThat(seen).as("the trash holds what the caller may bring back, not what is merely shared or published")
            .containsExactly(ALICE.writable());
    }

    @Test
    void shouldListNothingWhenTheUnscopedTrashIsCalled() {

        final List<OwnershipScope> seen = new CopyOnWriteArrayList<>();
        final ReactiveServiceFindAllDeletedOwned<Integer, Row> service = trashService(seen);

        JdkFlowAdapter.flowPublisherToFlux(service.findAllDeleted()).blockLast();

        assertThat(seen).as("a call site that passes no scope lists in the closed scope")
            .containsExactly(OwnershipScope.closed());
    }

    private static ReactiveServiceRestoreByIdOwned<Integer> restoreService(
        final List<OwnershipScope> seen, final CountingManager manager, final boolean outOfScope) {

        final ReactiveOutputPortRestoreByIdOwned<Integer> port = (scope, id) -> {

            seen.add(scope);

            if (outOfScope) {

                return ReactorFlow.toFlow(Mono.<Void>error(new NotFoundException(Row.class, id)));
            }
            return ReactorFlow.toFlow(Mono.<Void>empty());
        };

        return new ReactiveServiceRestoreByIdOwned<>() {

            @Override
            public ReactiveOutputPortRestoreByIdOwned<Integer> getReactiveOutputPortRestoreByIdOwned() {

                return port;
            }

            @Override
            public ReactiveWriteTransaction getWriteTransaction() {

                return new ReactiveWriteTransaction(manager);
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

    private static ReactiveServiceFindAllDeletedOwned<Integer, Row> trashService(final List<OwnershipScope> seen) {

        final ReactiveOutputPortFindAllDeletedOwned<Integer, Row> port = scope -> {

            seen.add(scope);
            return JdkFlowAdapter.publisherToFlowPublisher(Flux.just(new Row(1)));
        };

        return new ReactiveServiceFindAllDeletedOwned<>() {

            @Override
            public ReactiveOutputPortFindAllDeletedOwned<Integer, Row> getReactiveOutputPortFindAllDeletedOwned() {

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

    /** A transaction manager that only counts, so no database is needed. */
    private static final class CountingManager implements ReactiveTransactionManager {

        /** How many transactions committed. */
        private final AtomicInteger commits = new AtomicInteger();

        @Override
        public Mono<ReactiveTransaction> getReactiveTransaction(final @Nullable TransactionDefinition definition) {

            return Mono.just(new OpenTransaction());
        }

        @Override
        public Mono<Void> commit(final ReactiveTransaction transaction) {

            return Mono.fromRunnable(commits::incrementAndGet);
        }

        @Override
        public Mono<Void> rollback(final ReactiveTransaction transaction) {

            return Mono.empty();
        }
    }

    /** A new, active transaction with nothing behind it. */
    private static final class OpenTransaction implements ReactiveTransaction {

        @Override
        public boolean isNewTransaction() {

            return true;
        }

        @Override
        public void setRollbackOnly() {

            // Nothing to mark: the counting manager never rolls back.
        }

        @Override
        public boolean isRollbackOnly() {

            return false;
        }

        @Override
        public boolean isCompleted() {

            return false;
        }
    }

    private record Row(Integer id) implements Identifiable<Integer> {

        @Override
        public Integer getId() {

            return id;
        }
    }
}
