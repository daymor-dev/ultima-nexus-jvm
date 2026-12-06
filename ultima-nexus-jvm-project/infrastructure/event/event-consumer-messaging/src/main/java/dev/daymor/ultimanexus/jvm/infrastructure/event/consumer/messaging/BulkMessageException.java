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

import java.io.Serial;

/**
 * Thrown by an {@code ATOMIC} bulk message consumer when the batch did
 * not apply in full, so the broker routes the message to its dead-letter
 * queue.
 *
 * <p>
 * Under {@link dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic#ATOMIC}
 * a batch is all-or-nothing: either every item commits or none do. When
 * any item fails, the {@link BulkCommandDispatcher} rethrows this
 * exception so the inbound message is negatively acknowledged and the
 * configured broker dead-letter handling takes over — the failure is
 * recorded on the dead-letter queue rather than silently lost.
 * </p>
 *
 * {@snippet :
 * throw new BulkMessageException("saveAll", 3);
 * }
 *
 * @author Malcolm Rozé
 * @see    BulkCommandDispatcher
 * @since  0.9.0
 */
public class BulkMessageException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception naming the operation and the number of failed
     * items.
     *
     * @param operation    the bulk operation that failed (for example
     *                     {@code saveAll}).
     * @param failureCount the number of items that did not apply.
     */
    public BulkMessageException(final String operation, final int failureCount) {

        super("Atomic bulk "
            + operation
            + " did not apply in full: "
            + failureCount
            + " item(s) failed; routing the batch to the dead-letter queue");
    }
}
