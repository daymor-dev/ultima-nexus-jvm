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
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.ReactiveTransaction;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.annotation.BulkSafety;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.FilteredWriteBounds;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.OffsetPageRequest;
import dev.daymor.ultimanexus.jvm.application.exception.BulkSafetyViolationException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests {@link ReactiveFilteredWrites}: every matching row is written through the single-row write inside one
 * transaction, the affected-row cap refuses the whole request, a bound narrows the read, and a dry run is
 * rolled back.
 */
class ReactiveFilteredWritesTest {

    /** The affected-row cap every test runs under. */
    private static final int CAP = 3;

    /** The limits without a bound. */
    private static final BulkLimits LIMITS = BulkLimits.of(CAP, CAP, Map.of(), BulkSafety.OFF);

    /** The column the bounded write orders by. */
    private static final String ORDER_COLUMN = "code";

    /** The name every fake row carries. */
    private static final String ROW_NAME = "row";

    /** A bound of two rows. */
    private static final int TWO = 2;

    @Test
    @DisplayName("Should write every matching row once and report their count when the filter matches within the cap")
    void shouldWriteEveryMatchingRow() {

        final Recorder recorder = new Recorder(List.of(1L, 2L));
        final CountingManager manager = new CountingManager();

        final BulkResult<Long> result = run(recorder, LIMITS, manager);

        assertThat(result.affectedRows()).isEqualTo(TWO);
        assertThat(result.outcomes()).isEmpty();
        assertThat(recorder.written).containsExactly(1L, 2L);
        assertThat(manager.commits.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should write nothing and refuse the request when more rows match than the cap allows")
    void shouldRefuseWhenMoreRowsMatchThanTheCap() {

        final Recorder recorder = new Recorder(List.of(1L, 2L, 3L, 4L));
        final CountingManager manager = new CountingManager();

        StepVerifier.create(ReactorFlow.toMono(start(recorder, LIMITS, manager)))
            .expectError(BulkSafetyViolationException.class)
            .verify();

        assertThat(recorder.written).isEmpty();
        assertThat(manager.rollbacks.get()).isEqualTo(1);
        assertThat(recorder.fetchSize).isEqualTo(CAP + 1);
    }

    @Test
    @DisplayName("Should read only the bounded number of rows in the requested order when a limit is given")
    void shouldBoundTheReadByLimitAndOrder() {

        final Recorder recorder = new Recorder(List.of(1L, 2L));
        final BulkLimits bounded
            = new BulkLimits(CAP, CAP, Map.of(), BulkSafety.OFF, FilteredWriteBounds.bounded(TWO, ORDER_COLUMN));

        run(recorder, bounded, new CountingManager());

        assertThat(recorder.fetchSize).isEqualTo(TWO);
        assertThat(recorder.orderProperty).isEqualTo(ORDER_COLUMN);
    }

    @Test
    @DisplayName("Should roll the transaction back after executing the writes when the request is a dry run")
    void shouldRollBackTheDryRun() {

        final Recorder recorder = new Recorder(List.of(1L, 2L));
        final CountingManager manager = new CountingManager();
        final BulkLimits dryRun = new BulkLimits(CAP, CAP, Map.of(), BulkSafety.OFF, FilteredWriteBounds.dryRunOnly());

        final BulkResult<Long> result = run(recorder, dryRun, manager);

        assertThat(result.affectedRows()).isEqualTo(TWO);
        assertThat(recorder.written).containsExactly(1L, 2L);
        assertThat(manager.rollbacks.get()).isEqualTo(1);
        assertThat(manager.commits.get()).isZero();
    }

    @Test
    @DisplayName("Should count the matching rows without writing when a dry run has no transaction to roll back")
    void shouldNotWriteTheDryRunWithoutTransaction() {

        final Recorder recorder = new Recorder(List.of(1L, 2L));
        final BulkLimits dryRun = new BulkLimits(CAP, CAP, Map.of(), BulkSafety.OFF, FilteredWriteBounds.dryRunOnly());

        final BulkResult<Long> result = run(recorder, dryRun, null);

        assertThat(result.affectedRows()).isEqualTo(TWO);
        assertThat(recorder.written).isEmpty();
    }

    private static BulkResult<Long> run(
        final Recorder recorder, final BulkLimits limits, final @Nullable ReactiveTransactionManager manager) {

        final BulkResult<Long> result = ReactorFlow.toMono(start(recorder, limits, manager)).block();
        assertThat(result).isNotNull();
        return result;
    }

    private static Flow.Publisher<BulkResult<Long>> start(
        final Recorder recorder, final BulkLimits limits, final @Nullable ReactiveTransactionManager manager) {

        final Function<FindAllQuery<TestIdentifiable<Long>>, Flow.Publisher<TestIdentifiable<Long>>> find
            = recorder::find;
        final Function<TestIdentifiable<Long>, Flow.Publisher<?>> write = recorder::write;
        return ReactiveFilteredWrites.<Long, TestIdentifiable<Long>, Long>run(find, write, limits,
            new ReactiveWriteTransaction(manager));
    }

    private static final class Recorder {

        /** The identifiers the fake store holds. */
        private final List<Long> ids;

        /** The identifiers the single-row write ran for. */
        private final List<Long> written = new ArrayList<>();

        /** The page size of the last read. */
        private int fetchSize;

        /** The first sort property of the last read. */
        private @Nullable String orderProperty;

        Recorder(final List<Long> ids) {

            this.ids = ids;
        }

        Flow.Publisher<TestIdentifiable<Long>> find(final FindAllQuery<TestIdentifiable<Long>> query) {

            fetchSize = ((OffsetPageRequest) query.request()).size();
            query.order().sorts().stream().findFirst().ifPresent(sort -> orderProperty = sort.property());
            return ReactorFlow
                .toFlow(Flux.fromIterable(ids).take(fetchSize).map(id -> new TestIdentifiable<>(id, ROW_NAME)));
        }

        Flow.Publisher<?> write(final TestIdentifiable<Long> row) {

            return ReactorFlow.toFlow(Mono.fromRunnable(() -> written.add(row.getId())));
        }
    }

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

            if (transaction.isRollbackOnly()) {

                return Mono.fromRunnable(rollbacks::incrementAndGet);
            }
            return Mono.fromRunnable(commits::incrementAndGet);
        }

        @Override
        public Mono<Void> rollback(final ReactiveTransaction transaction) {

            return Mono.fromRunnable(rollbacks::incrementAndGet);
        }
    }

    private static final class OpenTransaction implements ReactiveTransaction {

        /** Whether the transaction was marked for rollback. */
        private boolean rollbackOnly;

        @Override
        public boolean isNewTransaction() {

            return true;
        }

        @Override
        public void setRollbackOnly() {

            rollbackOnly = true;
        }

        @Override
        public boolean isRollbackOnly() {

            return rollbackOnly;
        }

        @Override
        public boolean isCompleted() {

            return false;
        }
    }
}
