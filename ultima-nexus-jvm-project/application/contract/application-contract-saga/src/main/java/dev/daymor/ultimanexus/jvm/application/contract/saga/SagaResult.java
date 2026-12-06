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

package dev.daymor.ultimanexus.jvm.application.contract.saga;

import java.util.Objects;
import java.util.Optional;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

/**
 * The outcome of running a saga to completion, however it completed.
 *
 * <p>
 * A failed saga is returned rather than thrown, because a saga that
 * compensated cleanly is a normal business outcome — the order was not
 * placed because the payment declined — and not an exceptional one. The
 * caller decides how to render it; throwing would force every caller into
 * a catch block for the ordinary case.
 * </p>
 *
 * <p>
 * The record carries the full step-by-step log, so a caller can tell not
 * only that the saga failed but which step failed and what was undone.
 * </p>
 *
 * {@snippet :
 * SagaResult result = coordinator.run(definition, SagaContext.of("orderId", orderId));
 *
 * if (result.isSuccessful()) {
 *
 *     String receipt = result.context().require("receiptId", String.class);
 * } else if (!result.isConsistent()) {
 *
 *     alerting.raise("Saga left partial state", result.record());
 * }
 * }
 *
 * @param  record  the durable log of the execution.
 * @param  context the context as it stood when the saga ended.
 * @param  failure the failure that stopped the saga, or {@code null} when
 *                 it completed.
 * @author         Malcolm Rozé
 * @see            SagaCoordinatorPort
 * @since          0.9.0
 */
@SuppressFBWarnings(
    value = "EI_EXPOSE_REP",
    justification = "The failure is carried by reference on purpose: a caller inspecting why a saga unwound needs the "
        + "original throwable with its stack trace and cause chain, which copying would destroy.")
public record SagaResult(SagaRecord record, SagaContext context, @Nullable Throwable failure) {

    /**
     * Creates a saga result.
     *
     * @param record  the execution log, never {@code null}.
     * @param context the final context, never {@code null}.
     * @param failure the failure, or {@code null} on success.
     */
    public SagaResult {

        Objects.requireNonNull(record, "record");
        Objects.requireNonNull(context, "context");
    }

    /**
     * Creates the result of a saga whose every step committed.
     *
     * @param  record  the execution log, never {@code null}.
     * @param  context the final context, never {@code null}.
     * @return         the result, never {@code null}.
     */
    public static SagaResult completed(final SagaRecord record, final SagaContext context) {

        return new SagaResult(record, context, null);
    }

    /**
     * Creates the result of a saga that failed and unwound.
     *
     * @param  record  the execution log, never {@code null}.
     * @param  context the final context, never {@code null}.
     * @param  failure the failure that stopped it, never {@code null}.
     * @return         the result, never {@code null}.
     */
    public static SagaResult failed(final SagaRecord record, final SagaContext context, final Throwable failure) {

        Objects.requireNonNull(failure, "failure");
        return new SagaResult(record, context, failure);
    }

    /**
     * Returns the saga's terminal status.
     *
     * @return the status, never {@code null}.
     */
    public SagaStatus status() {

        return record.status();
    }

    /**
     * Returns whether every step committed.
     *
     * @return {@code true} when the transaction completed.
     */
    public boolean isSuccessful() {

        return record.status() == SagaStatus.COMPLETED;
    }

    /**
     * Returns whether the saga left the system consistent.
     *
     * <p>
     * True when the transaction either fully happened or was fully
     * undone. False only when a compensation failed, which is the case
     * needing attention.
     * </p>
     *
     * @return {@code true} when consistent.
     */
    public boolean isConsistent() {

        return record.status().isConsistent();
    }

    /**
     * Returns the failure that stopped the saga, if it failed.
     *
     * @return the failure, or empty when the saga completed.
     */
    public Optional<Throwable> failureIfAny() {

        return Optional.ofNullable(failure);
    }
}
