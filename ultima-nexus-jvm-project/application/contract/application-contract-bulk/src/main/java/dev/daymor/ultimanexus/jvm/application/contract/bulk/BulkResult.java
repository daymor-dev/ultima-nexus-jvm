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

package dev.daymor.ultimanexus.jvm.application.contract.bulk;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

/**
 * The response envelope returned by every bulk and filtered-write
 * operation.
 *
 * <p>
 * Body-driven operations populate {@link #outcomes()} with one
 * {@link BulkItemOutcome} per submitted item, in request order;
 * predicate-driven (filtered) operations leave {@link #outcomes()}
 * empty and report only the aggregate {@link #affectedRows()}
 * count, since a single {@code UPDATE … WHERE} / {@code DELETE …
 * WHERE} statement has no per-item granularity. The summary
 * counts ({@link #successCount()}, {@link #failureCount()},
 * {@link #affectedRows()}) are always populated.
 * </p>
 *
 * <p>
 * For body-driven operations {@link #affectedRows()} equals the
 * number of rows actually written (which may be less than
 * {@link #successCount()} when some successful outcomes are
 * {@link BulkItemStatus#SKIPPED} no-ops). For a dry-run
 * ({@code ?dryRun=true} / {@code Prefer: tx=rollback})
 * {@link #affectedRows()} is the count the operation <em>would
 * have</em> affected; the transaction is rolled back and
 * {@link #outcomes()} is empty. {@link #idempotencyKey()} echoes
 * back the {@code Idempotency-Key} request header when one was
 * supplied (whether this response is a fresh execution or a
 * cached replay), and is {@code null} otherwise.
 * </p>
 *
 * {@snippet :
 *
 * BulkResult<Company> bodyDriven = BulkResult.of(List.of(BulkItemOutcome.success(0, null, BulkItemStatus.CREATED, a),
 *     BulkItemOutcome.failure(1, null, BulkItemError.of(400, "name must not be blank"))), "7c4d1e2f-...");
 * // bodyDriven.successCount() == 1, failureCount() == 1, affectedRows() == 1
 *
 * BulkResult<Company> filtered = BulkResult.filtered(1247);
 * // filtered.outcomes().isEmpty(), affectedRows() == 1247
 * }
 *
 * @param  <T>            the item type carried by successful
 *                        outcomes (a domain model or a generated
 *                        output DTO); for filtered operations
 *                        there are no outcomes, so the type
 *                        parameter is vacuous.
 * @param  outcomes       the per-item outcomes in request order;
 *                        defensively copied; empty for filtered
 *                        operations.
 * @param  successCount   the number of successfully-processed
 *                        items (outcomes whose status is not
 *                        {@link BulkItemStatus#FAILED}); for a
 *                        filtered operation, {@code 1} on success
 *                        and {@code 0} on a no-op / dry-run.
 * @param  failureCount   the number of failed items; {@code 0}
 *                        for a successful filtered operation.
 * @param  affectedRows   the number of rows actually written (or,
 *                        for a dry-run, would have been written);
 *                        never negative.
 * @param  idempotencyKey the echoed {@code Idempotency-Key}
 *                        request header, or {@code null} when
 *                        none was supplied.
 * @author                Malcolm Rozé
 * @see                   BulkItemOutcome
 * @see                   BulkRequest
 * @since                 0.9.0
 */
public record BulkResult<T>(
    List<BulkItemOutcome<T>> outcomes, int successCount, int failureCount, int affectedRows,
    @Nullable String idempotencyKey) {

    /**
     * Canonical constructor defensively copying {@code outcomes}
     * and validating the count fields.
     *
     * @throws NullPointerException     when {@code outcomes} is
     *                                  {@code null}.
     * @throws IllegalArgumentException when any count is negative.
     */
    public BulkResult {

        Objects.requireNonNull(outcomes, "outcomes");
        outcomes = List.copyOf(outcomes);

        if (successCount < 0 || failureCount < 0 || affectedRows < 0) {

            throw new IllegalArgumentException("counts must not be negative (successCount="
                + successCount
                + ", failureCount="
                + failureCount
                + ", affectedRows="
                + affectedRows
                + ")");
        }
    }

    /**
     * Creates a body-driven result from the given outcomes,
     * deriving {@link #successCount()}, {@link #failureCount()},
     * and {@link #affectedRows()} from the list.
     *
     * <p>
     * {@code affectedRows} is taken as the number of outcomes
     * whose status is neither {@link BulkItemStatus#FAILED} nor
     * {@link BulkItemStatus#SKIPPED} — i.e. the rows the server
     * actually wrote.
     * </p>
     *
     * @param  <T>            the item type.
     * @param  outcomes       the per-item outcomes.
     * @param  idempotencyKey the echoed idempotency key, or
     *                        {@code null}.
     * @return                a new {@code BulkResult}.
     */
    public static <T> BulkResult<T> of(final List<BulkItemOutcome<T>> outcomes, @Nullable final String idempotencyKey) {

        int successes = 0;
        int failures = 0;
        int written = 0;

        for (final BulkItemOutcome<T> outcome: outcomes) {

            if (outcome.status() == BulkItemStatus.FAILED) {

                failures++;
            } else {

                successes++;

                if (outcome.status() != BulkItemStatus.SKIPPED) {

                    written++;
                }
            }
        }
        return new BulkResult<>(outcomes, successes, failures, written, idempotencyKey);
    }

    /**
     * Creates a predicate-driven (filtered) result with no
     * per-item outcomes, reporting only the affected-row count
     * and no idempotency key.
     *
     * @param  <T>          the (vacuous) item type.
     * @param  affectedRows the number of rows the filtered
     *                      statement affected (or would affect,
     *                      for a dry-run); never negative.
     * @return              a new {@code BulkResult} with empty
     *                      outcomes, {@code successCount == 1}
     *                      when {@code affectedRows > 0} else
     *                      {@code 0}, and {@code failureCount ==
     *                      0}.
     */
    public static <T> BulkResult<T> filtered(final int affectedRows) {

        return filtered(affectedRows, null);
    }

    /**
     * Creates a predicate-driven (filtered) result with no
     * per-item outcomes, reporting the affected-row count and an
     * echoed idempotency key.
     *
     * @param  <T>            the (vacuous) item type.
     * @param  affectedRows   the number of rows the filtered
     *                        statement affected (or would affect,
     *                        for a dry-run); never negative.
     * @param  idempotencyKey the echoed idempotency key, or
     *                        {@code null}.
     * @return                a new {@code BulkResult} with empty
     *                        outcomes.
     */
    public static <T> BulkResult<T> filtered(final int affectedRows, @Nullable final String idempotencyKey) {

        int successes = 0;

        if (affectedRows > 0) {

            successes = 1;
        }
        return new BulkResult<>(List.of(), successes, 0, affectedRows, idempotencyKey);
    }

    /**
     * Returns whether every processed item succeeded (no failed
     * outcomes).
     *
     * @return {@code true} when {@link #failureCount()} is zero.
     */
    public boolean allSucceeded() {

        return failureCount == 0;
    }

    /**
     * Returns whether some items succeeded and some failed — the
     * partial-success case that maps to HTTP 207 Multi-Status.
     *
     * @return {@code true} when both {@link #successCount()} and
     *         {@link #failureCount()} are positive.
     */
    public boolean isPartialSuccess() {

        return successCount > 0 && failureCount > 0;
    }

    /**
     * Returns a copy of this result with each successful outcome's
     * item mapped to a new type, preserving the summary counts and
     * the echoed idempotency key.
     *
     * <p>
     * A persistence adapter bridging the application-layer domain
     * type to its JPA entity repository uses this to translate the
     * entity-typed envelope a body-driven bulk operation returns
     * into a domain-typed envelope before handing it back to the
     * service. A filtered (predicate-driven) result has no outcomes,
     * so this returns an empty-outcome envelope with the counts
     * unchanged.
     * </p>
     *
     * {@snippet :
     *
     * BulkResult<CompanyEntity> entityResult = repository.saveAll(entities);
     *
     * BulkResult<Company> domainResult = entityResult.map(entityMapper::toDomain);
     * }
     *
     * @param  <R>    the mapped item type.
     * @param  mapper the function applied to each successful
     *                outcome's item; never {@code null}.
     * @return        a new {@code BulkResult} carrying the mapped
     *                outcomes and the same counts.
     */
    public <R> BulkResult<R> map(final Function<? super T, ? extends R> mapper) {

        Objects.requireNonNull(mapper, "mapper");
        final List<BulkItemOutcome<R>> mapped = new ArrayList<>(outcomes.size());

        for (final BulkItemOutcome<T> outcome: outcomes) {

            mapped.add(outcome.map(mapper));
        }
        return new BulkResult<>(mapped, successCount, failureCount, affectedRows, idempotencyKey);
    }
}
