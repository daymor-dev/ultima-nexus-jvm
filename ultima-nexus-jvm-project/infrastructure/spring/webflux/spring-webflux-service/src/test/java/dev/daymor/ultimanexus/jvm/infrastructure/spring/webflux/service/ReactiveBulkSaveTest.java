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
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.ReactiveTransaction;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemStatus;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link ReactiveBulkSave}: the per-item outcomes, the transaction boundary of each strategy and the
 * refusals of the whole request.
 */
class ReactiveBulkSaveTest {

    /** The caps every test runs under. */
    private static final BulkLimits LIMITS = BulkLimits.of(3, 100, Map.of(), BulkSafety.OFF);

    /** The commits of a best-effort series: the outer transaction and the two accepted savepoints. */
    private static final int OUTER_PLUS_SURVIVORS = 3;

    /** The HTTP status a domain refusal is reported with. */
    private static final int BAD_REQUEST = 400;

    /** The message of the refused item. */
    private static final String REFUSED = "refused";

    @Test
    @DisplayName("Should create every item and echo the names when all items are accepted")
    void shouldCreateEveryItemAndEchoNamesWhenAllAccepted() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request
            = new BulkRequest<>(List.of(item(1), item(2)), List.of("a", "b"), BulkStrategy.PARTIAL, null);

        final BulkResult<TestIdentifiable<Long>> result
            = run(request, BulkStrategy.PARTIAL, manager, ReactiveBulkSaveTest::store);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.CREATED, BulkItemStatus.CREATED);
        assertThat(result.outcomes()).extracting(BulkItemOutcome::clientId).containsExactly("a", "b");
        assertThat(manager.commits).as("each item committed on its own").hasValue(2);
    }

    @Test
    @DisplayName("Should report the refused item in its own slot and keep the rest when the strategy is partial")
    void shouldKeepTheRestWhenOneItemRefusedUnderPartial() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request
            = new BulkRequest<>(List.of(item(1), refusedItem(), item(3)), null, BulkStrategy.PARTIAL, null);

        final BulkResult<TestIdentifiable<Long>> result
            = run(request, BulkStrategy.PARTIAL, manager, ReactiveBulkSaveTest::store);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.CREATED, BulkItemStatus.FAILED, BulkItemStatus.CREATED);
        assertThat(result.outcomes().get(1).error()).isNotNull();
        assertThat(result.outcomes().get(1).error().status()).isEqualTo(BAD_REQUEST);
        assertThat(manager.commits).as("the refused item rolled back alone").hasValue(2);
        assertThat(manager.rollbacks).hasValue(1);
    }

    @Test
    @DisplayName("Should roll everything back and skip the other items when the strategy is all-or-nothing")
    void shouldRollBackAndSkipTheOthersUnderAllOrNothing() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request
            = new BulkRequest<>(List.of(item(1), refusedItem(), item(3)), null, BulkStrategy.ALL_OR_NOTHING, null);

        final BulkResult<TestIdentifiable<Long>> result
            = run(request, BulkStrategy.PARTIAL, manager, ReactiveBulkSaveTest::store);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.SKIPPED, BulkItemStatus.FAILED, BulkItemStatus.SKIPPED);
        assertThat(manager.commits).as("nothing committed").hasValue(0);
        assertThat(manager.rollbacks).as("one transaction for the series, rolled back").hasValue(1);
    }

    @Test
    @DisplayName("Should commit once for the whole series when all-or-nothing succeeds")
    void shouldCommitOnceWhenAllOrNothingSucceeds() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request
            = new BulkRequest<>(List.of(item(1), item(2)), null, BulkStrategy.ALL_OR_NOTHING, null);

        final BulkResult<TestIdentifiable<Long>> result
            = run(request, BulkStrategy.PARTIAL, manager, ReactiveBulkSaveTest::store);

        assertThat(result.allSucceeded()).isTrue();
        assertThat(manager.commits).hasValue(1);
    }

    @Test
    @DisplayName("Should roll a refused item back to its savepoint and commit the rest once when best-effort")
    void shouldRollRefusedItemBackToSavepointWhenBestEffort() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request
            = new BulkRequest<>(List.of(item(1), refusedItem(), item(3)), null, BulkStrategy.BEST_EFFORT, null);

        final BulkResult<TestIdentifiable<Long>> result
            = run(request, BulkStrategy.PARTIAL, manager, ReactiveBulkSaveTest::store);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.CREATED, BulkItemStatus.FAILED, BulkItemStatus.CREATED);
        assertThat(manager.propagations).as("one outer transaction, then one savepoint per item")
            .containsExactly(TransactionDefinition.PROPAGATION_REQUIRED, TransactionDefinition.PROPAGATION_NESTED,
                TransactionDefinition.PROPAGATION_NESTED, TransactionDefinition.PROPAGATION_NESTED);
        assertThat(manager.rollbacks).as("only the refused item's savepoint rolled back").hasValue(1);
        assertThat(manager.commits).as("the outer transaction and the two accepted savepoints")
            .hasValue(OUTER_PLUS_SURVIVORS);
    }

    @Test
    @DisplayName("Should use the default strategy when the request names none")
    void shouldUseDefaultStrategyWhenRequestNamesNone() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request = BulkRequest.of(List.of(item(1), refusedItem()));

        final BulkResult<TestIdentifiable<Long>> result
            = run(request, BulkStrategy.ALL_OR_NOTHING, manager, ReactiveBulkSaveTest::store);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.SKIPPED, BulkItemStatus.FAILED);
    }

    @Test
    @DisplayName("Should refuse the whole request without touching a row when it exceeds the item cap")
    void shouldRefuseWholeRequestWhenOverCap() {

        final AtomicInteger saves = new AtomicInteger();
        final BulkRequest<TestIdentifiable<Long>> request = BulkRequest.of(List.of(item(1), item(2), item(3), item(4)));

        StepVerifier.create(ReactorFlow.toMono(ReactiveBulkSave.run(request, LIMITS, BulkStrategy.PARTIAL, model -> {

            saves.incrementAndGet();
            return store(model);
        }, new ReactiveWriteTransaction(null)))).expectError(InvalidInputException.class).verify();
        assertThat(saves).hasValue(0);
    }

    @Test
    @DisplayName("Should reject the whole strict request after rolling back when an item fails")
    void shouldRejectStrictRequestWhenAnItemFails() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request
            = new BulkRequest<>(List.of(item(1), refusedItem()), null, null, Boolean.TRUE);

        StepVerifier
            .create(ReactorFlow.toMono(ReactiveBulkSave.run(request, LIMITS, BulkStrategy.PARTIAL,
                ReactiveBulkSaveTest::store, new ReactiveWriteTransaction(manager))))
            .expectError(InvalidInputException.class)
            .verify();
        assertThat(manager.commits).hasValue(0);
    }

    @Test
    @DisplayName("Should fail the request when an item raises a defect that is not a domain refusal")
    void shouldFailRequestWhenItemRaisesDefect() {

        final BulkRequest<TestIdentifiable<Long>> request = BulkRequest.of(List.of(item(1)));

        StepVerifier.create(ReactorFlow.toMono(ReactiveBulkSave.run(request, LIMITS, BulkStrategy.PARTIAL,
            model -> ReactorFlow.toFlow(Mono.error(new IllegalStateException("defect"))),
            new ReactiveWriteTransaction(null)))).expectError(IllegalStateException.class).verify();
    }

    private static BulkResult<TestIdentifiable<Long>> run(
        final BulkRequest<TestIdentifiable<Long>> request, final BulkStrategy defaultStrategy,
        final CountingManager manager,
        final Function<TestIdentifiable<Long>, Flow.Publisher<TestIdentifiable<Long>>> saver) {

        final BulkResult<TestIdentifiable<Long>> result = ReactorFlow
            .toMono(
                ReactiveBulkSave.run(request, LIMITS, defaultStrategy, saver, new ReactiveWriteTransaction(manager)))
            .block();

        assertThat(result).isNotNull();
        return result;
    }

    private static TestIdentifiable<Long> item(final long id) {

        return new TestIdentifiable<>(id, "item-" + id);
    }

    private static TestIdentifiable<Long> refusedItem() {

        return new TestIdentifiable<>(null, REFUSED);
    }

    private static Flow.Publisher<TestIdentifiable<Long>> store(final TestIdentifiable<Long> model) {

        if (REFUSED.equals(model.name())) {

            return ReactorFlow.toFlow(Mono.error(new InvalidInputException("refused item")));
        }
        return ReactorFlow.toFlow(Mono.just(model));
    }

    /** A transaction manager that only counts, so no database is needed. */
    private static final class CountingManager implements ReactiveTransactionManager {

        /** The committed transactions. */
        private final AtomicInteger commits = new AtomicInteger();

        /** The rolled-back transactions. */
        private final AtomicInteger rollbacks = new AtomicInteger();

        /** The propagation behaviour of every transaction opened, in order. */
        private final List<Integer> propagations = new CopyOnWriteArrayList<>();

        @Override
        public Mono<ReactiveTransaction> getReactiveTransaction(final @Nullable TransactionDefinition definition) {

            if (definition != null) {

                propagations.add(definition.getPropagationBehavior());
            }
            return Mono.just(new OpenTransaction());
        }

        @Override
        public Mono<Void> commit(final ReactiveTransaction transaction) {

            return Mono.fromRunnable(commits::incrementAndGet);
        }

        @Override
        public Mono<Void> rollback(final ReactiveTransaction transaction) {

            return Mono.fromRunnable(rollbacks::incrementAndGet);
        }
    }

    private static final class OpenTransaction implements ReactiveTransaction {

        @Override
        public boolean isNewTransaction() {

            return true;
        }

        @Override
        public void setRollbackOnly() {

            // Nothing to mark: the counting manager keeps no state.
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
}
