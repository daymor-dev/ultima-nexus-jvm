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

package dev.daymor.ultimanexus.jvm.infrastructure.event.consumer.messaging;

import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkLimits;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;

/**
 * How a {@link BulkCommandDispatcher} runs a batch: the safety caps it applies
 * and what happens to a batch with a failed item.
 *
 * <p>
 * The limits are resolved from the same {@code @Bulk} configuration the REST
 * controller uses, so the two transports share one safety cap; the semantic
 * decides whether a failed item dead-letters the whole message or is only
 * logged.
 * </p>
 *
 * {@snippet :
 *
 * BulkDispatchPolicy policy = new BulkDispatchPolicy(limits, BulkDeliverySemantic.ATOMIC);
 * }
 *
 * @param  limits   the resolved per-entity bulk safety limits.
 * @param  semantic how a batch with a failed item is handled.
 * @author          Malcolm Rozé
 * @see             BulkCommandDispatcher
 * @since           0.9.0
 */
public record BulkDispatchPolicy(BulkLimits limits, BulkDeliverySemantic semantic) {

    /** Logs the per-item failures of a {@code BEST_EFFORT} batch. */
    private static final Logger LOG = LoggerFactory.getLogger(BulkDispatchPolicy.class);

    /**
     * Canonical constructor rejecting absent components.
     *
     * @param limits   the resolved bulk limits.
     * @param semantic the bulk delivery semantic.
     */
    public BulkDispatchPolicy {

        Objects.requireNonNull(limits, "limits");
        Objects.requireNonNull(semantic, "semantic");
    }

    /**
     * Returns the strategy a batch runs under: all-or-nothing for an {@link BulkDeliverySemantic#ATOMIC} delivery,
     * partial otherwise, so a best-effort batch commits the items that succeed.
     *
     * @return the bulk strategy the use case is asked to apply.
     */
    public BulkStrategy strategy() {

        if (semantic == BulkDeliverySemantic.ATOMIC) {

            return BulkStrategy.ALL_OR_NOTHING;
        }
        return BulkStrategy.PARTIAL;
    }

    /**
     * Applies the delivery semantic to a finished batch: an atomic batch with a failed item is refused with a
     * {@link BulkMessageException} so the message is not lost, a best-effort one logs the skipped items at
     * {@code WARN}.
     *
     * @param  operation            the bulk operation label used in diagnostics.
     * @param  result               the batch outcome.
     * @throws BulkMessageException when an atomic batch has a failed item.
     */
    public void enforce(final String operation, final BulkResult<?> result) {

        if (result.failureCount() <= 0) {

            return;
        }

        if (semantic == BulkDeliverySemantic.ATOMIC) {

            throw new BulkMessageException(operation, result.failureCount());
        }

        if (LOG.isWarnEnabled()) {

            LOG.warn("Best-effort bulk {} committed {} item(s) and skipped {} failed item(s)", operation,
                result.successCount(), result.failureCount());
        }
    }
}
