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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.bulk;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiFunction;
import java.util.function.IntFunction;

import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkItemOutcome;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricTag;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.NoOpMetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.OperationMetricNames;
import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * {@link BulkTransactionExecutor} implementation backed by a
 * Spring {@link PlatformTransactionManager}.
 *
 * <p>
 * {@link BulkStrategy#ALL_OR_NOTHING} runs every item inside a
 * single {@link TransactionTemplate} execution; the first per-item
 * exception is caught inside the callback, recorded, and the
 * transaction is marked rollback-only so the whole batch unwinds —
 * the returned list then reports that item as {@code FAILED} and
 * every other item as {@code SKIPPED}.
 * {@link BulkStrategy#PARTIAL} executes each item in its own
 * {@code PROPAGATION_REQUIRES_NEW} template execution, catching
 * per-item failures so committed siblings survive.
 * {@link BulkStrategy#BEST_EFFORT} runs the whole series inside one
 * {@link TransactionTemplate} execution, taking a savepoint before
 * each item and rolling back to it on that item's failure, so the
 * surviving items still commit when the transaction completes.
 * </p>
 *
 * <p>
 * "Per-item failure" here means a {@link BaseException} (the
 * framework's validation / not-found / precondition family), a
 * Spring {@link DataAccessException} (the translated persistence
 * failure — integrity violation, optimistic lock, …, including the
 * one a per-item flush translates a store's own exception into);
 * any other runtime exception is
 * an infrastructure or programming fault and is allowed to
 * propagate so it is not silently swallowed as a per-item outcome.
 * </p>
 *
 * <p>
 * A constraint violation on a malformed item (a {@code NOT NULL}
 * column, a unique index, …) is only raised by the persistence
 * provider at flush time, which by default is deferred to
 * transaction commit — long after the offending item's closure has
 * returned. To attribute such a failure to the item that caused it
 * (so {@link BulkStrategy#PARTIAL} reports {@code successCount = N-1,
 * failureCount = 1} rather than an all-success batch the commit then
 * rolls back wholesale), the executor flushes the shared
 * transaction-aware store session immediately after each
 * successful closure, inside the same {@code try} block — when a
 * per-item flush is wired (the JPA auto-configuration wires one that
 * flushes the shared entity manager and translates its exceptions
 * into {@link DataAccessException}). Applications on a store that
 * writes through at once (JDBC, jOOQ, R2DBC) get the un-flushed
 * behaviour, which is correct for them.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    BulkTransactionExecutor
 * @since  0.9.0
 */
@SuppressWarnings("PMD.CouplingBetweenObjects")
public final class SpringBulkTransactionExecutor implements BulkTransactionExecutor {

    /** Low-cardinality tag key carrying the bulk strategy on the batch-size summary. */
    private static final String STRATEGY_TAG = "strategy";

    /** Read-write template wrapping the whole series — used by ALL_OR_NOTHING and BEST_EFFORT. */
    private final TransactionTemplate wholeSeriesTemplate;

    /** Read-write, {@code REQUIRES_NEW} template applied once per item — used by PARTIAL. */
    private final TransactionTemplate requiresNewTemplate;

    /** Read-only template wrapping a whole-request verification. */
    private final TransactionTemplate verificationTemplate;

    /**
     * Flushes the store session after each per-item closure so a
     * deferred constraint violation surfaces against the offending
     * item; a no-op for a store that writes through.
     */
    private final Runnable perItemFlush;

    /** Records the batch size of each bulk execution, tagged by strategy. */
    private final MetricsRecorder metrics;

    /**
     * Creates an executor demarcating against the given transaction
     * manager, without a per-item flush target — deferred constraint
     * violations surface at commit rather than per item.
     *
     * @param  transactionManager   the application's transaction
     *                              manager; never {@code null}.
     * @throws NullPointerException when {@code transactionManager}
     *                              is {@code null}.
     */
    public SpringBulkTransactionExecutor(final PlatformTransactionManager transactionManager) {

        this(transactionManager, null, new NoOpMetricsRecorder());
    }

    /**
     * Creates an executor demarcating against the given transaction
     * manager and flushing {@code flushTarget} after each per-item
     * closure so a malformed item's constraint violation is caught
     * and recorded against that item.
     *
     * @param  transactionManager   the application's transaction
     *                              manager; never {@code null}.
     * @param  flushTarget          the per-item flush
     *                              store session flush to run after each
     *                              item, or {@code null} to skip the
     *                              per-item flush.
     * @throws NullPointerException when {@code transactionManager}
     *                              is {@code null}.
     */
    public SpringBulkTransactionExecutor(
        final PlatformTransactionManager transactionManager, @Nullable final Runnable flushTarget) {

        this(transactionManager, flushTarget, new NoOpMetricsRecorder());
    }

    /**
     * Creates an executor demarcating against the given transaction
     * manager, flushing {@code flushTarget} after each item, and
     * recording the batch size of each execution through the given
     * recorder.
     *
     * @param  transactionManager   the application's transaction
     *                              manager; never {@code null}.
     * @param  flushTarget          the per-item flush
     *                              store session flush to run after each
     *                              item, or {@code null} to skip the
     *                              per-item flush.
     * @param  metrics              the recorder for the bulk
     *                              batch-size summary; never
     *                              {@code null}.
     * @throws NullPointerException when {@code transactionManager} or
     *                              {@code metrics} is {@code null}.
     */
    public SpringBulkTransactionExecutor(
        final PlatformTransactionManager transactionManager, @Nullable final Runnable flushTarget,
        final MetricsRecorder metrics) {

        Objects.requireNonNull(transactionManager, "transactionManager");
        this.metrics = Objects.requireNonNull(metrics, "metrics");
        this.wholeSeriesTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTemplate = new TransactionTemplate(transactionManager);
        this.requiresNewTemplate.setPropagationBehaviorName("PROPAGATION_REQUIRES_NEW");
        this.verificationTemplate = new TransactionTemplate(transactionManager);
        this.verificationTemplate.setReadOnly(true);
        this.perItemFlush = perItemFlushFor(flushTarget);
    }

    private static Runnable perItemFlushFor(@Nullable final Runnable flushTarget) {

        if (flushTarget == null) {

            return () -> {

                // no per-item flush for a store that writes through
            };
        }
        return flushTarget;
    }

    private <R> BulkItemOutcome<R> applyAndFlush(final int index, final IntFunction<BulkItemOutcome<R>> perItemWork) {

        final BulkItemOutcome<R> outcome = perItemWork.apply(index);
        perItemFlush.run();
        return outcome;
    }

    @Override
    public <R> List<BulkItemOutcome<R>> execute(
        final BulkStrategy strategy, final int itemCount, final IntFunction<BulkItemOutcome<R>> perItemWork,
        final BiFunction<Integer, Throwable, BulkItemOutcome<R>> failedOutcome,
        final IntFunction<BulkItemOutcome<R>> skippedOutcome) {

        Objects.requireNonNull(strategy, STRATEGY_TAG);
        Objects.requireNonNull(perItemWork, "perItemWork");
        Objects.requireNonNull(failedOutcome, "failedOutcome");
        Objects.requireNonNull(skippedOutcome, "skippedOutcome");

        metrics.summary(OperationMetricNames.BULK_BATCH_SIZE, itemCount,
            List.of(MetricTag.of(STRATEGY_TAG, strategy.name())));

        return switch (strategy) {

            case ALL_OR_NOTHING -> executeAllOrNothing(itemCount, perItemWork, failedOutcome, skippedOutcome);
            case PARTIAL -> executePartial(itemCount, perItemWork, failedOutcome);
            case BEST_EFFORT -> executeBestEffort(itemCount, perItemWork, failedOutcome);
        };
    }

    @Override
    public void verify(final Runnable check) {

        Objects.requireNonNull(check, "check");
        verificationTemplate.executeWithoutResult(status -> check.run());
    }

    private <R> List<BulkItemOutcome<R>> executeAllOrNothing(
        final int itemCount, final IntFunction<BulkItemOutcome<R>> perItemWork,
        final BiFunction<Integer, Throwable, BulkItemOutcome<R>> failedOutcome,
        final IntFunction<BulkItemOutcome<R>> skippedOutcome) {

        final FailedItem failedItem = new FailedItem();
        final List<BulkItemOutcome<R>> committed = wholeSeriesTemplate.execute(status -> {

            final List<BulkItemOutcome<R>> outcomes = new ArrayList<>(itemCount);

            for (int index = 0; index < itemCount; index++) {

                try {

                    outcomes.add(applyAndFlush(index, perItemWork));
                } catch (final BaseException | DataAccessException ex) {

                    failedItem.record(index, ex);
                    status.setRollbackOnly();
                    return List.of();
                }
            }
            return outcomes;
        });

        if (failedItem.isPresent()) {

            return buildAllOrNothingFailure(itemCount, failedItem, failedOutcome, skippedOutcome);
        }

        if (committed == null) {

            return List.of();
        }
        return committed;
    }

    private static <R> List<BulkItemOutcome<R>> buildAllOrNothingFailure(
        final int itemCount, final FailedItem failedItem,
        final BiFunction<Integer, Throwable, BulkItemOutcome<R>> failedOutcome,
        final IntFunction<BulkItemOutcome<R>> skippedOutcome) {

        final List<BulkItemOutcome<R>> outcomes = new ArrayList<>(itemCount);

        for (int index = 0; index < itemCount; index++) {

            if (index == failedItem.failedIndex()) {

                outcomes.add(failedOutcome.apply(index, failedItem.failedCause()));
            } else {

                outcomes.add(skippedOutcome.apply(index));
            }
        }
        return outcomes;
    }

    private <R> List<BulkItemOutcome<R>> executePartial(
        final int itemCount, final IntFunction<BulkItemOutcome<R>> perItemWork,
        final BiFunction<Integer, Throwable, BulkItemOutcome<R>> failedOutcome) {

        final List<BulkItemOutcome<R>> outcomes = new ArrayList<>(itemCount);

        for (int index = 0; index < itemCount; index++) {

            final int current = index;

            try {

                outcomes.add(requiresNewTemplate.execute(status -> applyAndFlush(current, perItemWork)));
            } catch (final BaseException | DataAccessException ex) {

                outcomes.add(failedOutcome.apply(current, ex));
            }
        }
        return outcomes;
    }

    private <R> List<BulkItemOutcome<R>> executeBestEffort(
        final int itemCount, final IntFunction<BulkItemOutcome<R>> perItemWork,
        final BiFunction<Integer, Throwable, BulkItemOutcome<R>> failedOutcome) {

        final List<BulkItemOutcome<R>> outcomes = wholeSeriesTemplate.execute(status -> {

            final List<BulkItemOutcome<R>> collected = new ArrayList<>(itemCount);

            for (int index = 0; index < itemCount; index++) {

                runSavepointedItem(status, index, perItemWork, failedOutcome, collected);
            }
            return collected;
        });

        if (outcomes == null) {

            return List.of();
        }
        return outcomes;
    }

    private <R> void runSavepointedItem(
        final TransactionStatus status, final int index, final IntFunction<BulkItemOutcome<R>> perItemWork,
        final BiFunction<Integer, Throwable, BulkItemOutcome<R>> failedOutcome, final List<BulkItemOutcome<R>> sink) {

        final Object savepoint = status.createSavepoint();

        try {

            sink.add(applyAndFlush(index, perItemWork));
            status.releaseSavepoint(savepoint);
        } catch (final BaseException | DataAccessException ex) {

            status.rollbackToSavepoint(savepoint);
            sink.add(failedOutcome.apply(index, ex));
        }
    }
}
