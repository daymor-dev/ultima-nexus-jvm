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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiFunction;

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
import dev.daymor.ultimanexus.jvm.application.contract.patch.MergePatch;
import dev.daymor.ultimanexus.jvm.application.contract.patch.Patch;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link ReactiveBulkWrites}: the per-item outcomes of a bulk replace, patch and delete, the identifier a
 * replace requires, the skipped delete of an absent row, the transaction boundary and the refusals of the whole
 * request.
 */
class ReactiveBulkWritesTest {

    /** The caps every test runs under. */
    private static final BulkLimits LIMITS = BulkLimits.of(3, 100, Map.of(), BulkSafety.OFF);

    /** Identifier constant. */
    private static final long FIRST = 1L;

    /** Identifier constant. */
    private static final long THREE = 3L;

    /** Identifier constant. */
    private static final long FOUR = 4L;

    /** Identifier constant. */
    private static final long SEVEN = 7L;

    /** Identifier constant. */
    private static final long EIGHT = 8L;

    /** The message of the refused item. */
    private static final String REFUSED = "refused";

    @Test
    @DisplayName("Should replace every item and echo the names when all items are accepted")
    void shouldReplaceEveryItemAndEchoNames() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request
            = new BulkRequest<>(List.of(item(1), item(2)), List.of("a", "b"), BulkStrategy.PARTIAL, null);

        final BulkResult<TestIdentifiable<Long>> result = replace(request, BulkStrategy.PARTIAL, manager);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.UPDATED, BulkItemStatus.UPDATED);
        assertThat(result.outcomes()).extracting(BulkItemOutcome::clientId).containsExactly("a", "b");
        assertThat(manager.commits).as("each item committed on its own").hasValue(2);
    }

    @Test
    @DisplayName("Should report an item without an identifier as failed in its own slot and keep the rest")
    void shouldFailTheItemCarryingNoIdentifier() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request
            = BulkRequest.of(List.of(item(1), new TestIdentifiable<>(null, "anonymous"), item(3)));

        final BulkResult<TestIdentifiable<Long>> result = replace(request, BulkStrategy.PARTIAL, manager);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.UPDATED, BulkItemStatus.FAILED, BulkItemStatus.UPDATED);
        assertThat(result.outcomes().get(1).error().title()).contains("index 1").contains("no identifier");
    }

    @Test
    @DisplayName("Should roll everything back and skip the other items when a replace is all-or-nothing")
    void shouldRollBackAndSkipTheOthersUnderAllOrNothing() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request
            = new BulkRequest<>(List.of(item(1), refusedItem(2), item(3)), null, BulkStrategy.ALL_OR_NOTHING, null);

        final BulkResult<TestIdentifiable<Long>> result = replace(request, BulkStrategy.PARTIAL, manager);

        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.SKIPPED, BulkItemStatus.FAILED, BulkItemStatus.SKIPPED);
        assertThat(manager.commits).as("nothing committed").hasValue(0);
        assertThat(manager.rollbacks).hasValue(1);
    }

    @Test
    @DisplayName("Should reject the whole strict replace after rolling back when an item fails")
    void shouldRejectStrictReplaceWhenAnItemFails() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<TestIdentifiable<Long>> request
            = new BulkRequest<>(List.of(item(1), refusedItem(2)), null, null, Boolean.TRUE);

        StepVerifier
            .create(ReactorFlow.toMono(ReactiveBulkWrites.updateAll(request, LIMITS, BulkStrategy.PARTIAL,
                ReactiveBulkWritesTest::replaced, new ReactiveWriteTransaction(manager))))
            .expectError(InvalidInputException.class)
            .verify();
    }

    @Test
    @DisplayName("Should refuse the whole replace without touching a row when it exceeds the item cap")
    void shouldRefuseWholeReplaceWhenOverCap() {

        final AtomicInteger writes = new AtomicInteger();
        final BulkRequest<TestIdentifiable<Long>> request = BulkRequest.of(List.of(item(1), item(2), item(3), item(4)));

        final BiFunction<Long, TestIdentifiable<Long>, Flow.Publisher<TestIdentifiable<Long>>> counting
            = (id, model) -> {

                writes.incrementAndGet();
                return replaced(id, model);
            };
        final Flow.Publisher<BulkResult<TestIdentifiable<Long>>> result = ReactiveBulkWrites.updateAll(request, LIMITS,
            BulkStrategy.PARTIAL, counting, new ReactiveWriteTransaction(null));

        StepVerifier.create(ReactorFlow.toMono(result)).expectError(InvalidInputException.class).verify();
        assertThat(writes).hasValue(0);
    }

    @Test
    @DisplayName("Should patch the row each target names and report it updated")
    void shouldPatchTheRowEachTargetNames() {

        final CountingManager manager = new CountingManager();
        final BulkRequest<Patch> request
            = new BulkRequest<>(List.of(patch(), patch()), List.of("p", "q"), BulkStrategy.PARTIAL, null);
        final List<Long> patched = new ArrayList<>();

        final BulkResult<TestIdentifiable<Long>> result
            = ReactorFlow.toMono(ReactiveBulkWrites.<Long, TestIdentifiable<Long>>patchAll(request,
                List.of(SEVEN, EIGHT), LIMITS, BulkStrategy.PARTIAL, (id, patch) -> {

                    patched.add(id);
                    return ReactorFlow.toFlow(Mono.just(item(id)));
                }, new ReactiveWriteTransaction(manager))).block();

        assertThat(result).isNotNull();
        assertThat(patched).containsExactly(SEVEN, EIGHT);
        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.UPDATED, BulkItemStatus.UPDATED);
        assertThat(result.outcomes()).extracting(BulkItemOutcome::clientId).containsExactly("p", "q");
    }

    @Test
    @DisplayName("Should refuse the whole patch when the targets do not line up with the patches")
    void shouldRefuseWholePatchWhenTargetsDoNotLineUp() {

        final BulkRequest<Patch> request = BulkRequest.of(List.of(patch(), patch()));

        StepVerifier.create(ReactorFlow.toMono(ReactiveBulkWrites.<Long, TestIdentifiable<Long>>patchAll(request,
            List.of(SEVEN), LIMITS, BulkStrategy.PARTIAL, (id, patch) -> ReactorFlow.toFlow(Mono.just(item(id))),
            new ReactiveWriteTransaction(null)))).expectError(InvalidInputException.class).verify();
    }

    @Test
    @DisplayName("Should delete the rows that are there and skip the identifiers that are not")
    void shouldDeleteFoundRowsAndSkipAbsentOnes() {

        final CountingManager manager = new CountingManager();
        final List<Long> deleted = new ArrayList<>();

        final BulkResult<Long> result = ReactorFlow.toMono(ReactiveBulkWrites.<Long>deleteAll(List.of(1L, 2L, THREE),
            LIMITS, BulkStrategy.PARTIAL, id -> ReactorFlow.toFlow(Mono.just(id != 2L)), id -> {

                deleted.add(id);
                return ReactorFlow.toFlow(Mono.<Void>empty());
            }, new ReactiveWriteTransaction(manager))).block();

        assertThat(result).isNotNull();
        assertThat(deleted).containsExactly(1L, THREE);
        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.DELETED, BulkItemStatus.SKIPPED, BulkItemStatus.DELETED);
        assertThat(result.outcomes()).extracting(BulkItemOutcome::item).containsExactly(1L, 2L, THREE);
    }

    @Test
    @DisplayName("Should report a refused delete in its own slot and keep the rest under partial")
    void shouldReportRefusedDeleteInItsOwnSlot() {

        final CountingManager manager = new CountingManager();

        final BulkResult<Long> result = ReactorFlow.toMono(ReactiveBulkWrites.<Long>deleteAll(List.of(1L, 2L), LIMITS,
            BulkStrategy.PARTIAL, id -> ReactorFlow.toFlow(Mono.just(true)), id -> {

                if (id == FIRST) {

                    return ReactorFlow.toFlow(Mono.<Void>error(new InvalidInputException(REFUSED)));
                }
                return ReactorFlow.toFlow(Mono.<Void>empty());
            }, new ReactiveWriteTransaction(manager))).block();

        assertThat(result).isNotNull();
        assertThat(result.outcomes()).extracting(BulkItemOutcome::status)
            .containsExactly(BulkItemStatus.FAILED, BulkItemStatus.DELETED);
        assertThat(manager.rollbacks).hasValue(1);
        assertThat(manager.commits).hasValue(1);
    }

    @Test
    @DisplayName("Should refuse the whole delete without touching a row when it exceeds the item cap")
    void shouldRefuseWholeDeleteWhenOverCap() {

        final AtomicInteger deletes = new AtomicInteger();

        StepVerifier.create(ReactorFlow.toMono(ReactiveBulkWrites.<Long>deleteAll(List.of(1L, 2L, THREE, FOUR), LIMITS,
            BulkStrategy.PARTIAL, id -> ReactorFlow.toFlow(Mono.just(true)), id -> {

                deletes.incrementAndGet();
                return ReactorFlow.toFlow(Mono.<Void>empty());
            }, new ReactiveWriteTransaction(null)))).expectError(InvalidInputException.class).verify();
        assertThat(deletes).hasValue(0);
    }

    private static BulkResult<TestIdentifiable<Long>> replace(
        final BulkRequest<TestIdentifiable<Long>> request, final BulkStrategy defaultStrategy,
        final CountingManager manager) {

        final BiFunction<Long, TestIdentifiable<Long>, Flow.Publisher<TestIdentifiable<Long>>> updater
            = ReactiveBulkWritesTest::replaced;
        final BulkResult<TestIdentifiable<Long>> result = ReactorFlow.toMono(ReactiveBulkWrites.updateAll(request,
            LIMITS, defaultStrategy, updater, new ReactiveWriteTransaction(manager))).block();

        assertThat(result).isNotNull();
        return result;
    }

    private static Patch patch() {

        return new MergePatch(Map.of());
    }

    private static TestIdentifiable<Long> item(final long id) {

        return new TestIdentifiable<>(id, "item-" + id);
    }

    private static TestIdentifiable<Long> refusedItem(final long id) {

        return new TestIdentifiable<>(id, REFUSED);
    }

    private static Flow.Publisher<TestIdentifiable<Long>> replaced(final Long id, final TestIdentifiable<Long> model) {

        Objects.requireNonNull(id, "id");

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
