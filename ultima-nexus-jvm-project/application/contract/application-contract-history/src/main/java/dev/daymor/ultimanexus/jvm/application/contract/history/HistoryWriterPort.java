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

package dev.daymor.ultimanexus.jvm.application.contract.history;

/**
 * The inbound seam a recorded revision is appended through.
 *
 * <p>
 * The write half of the history surface, and deliberately
 * append-only: an audit trail that could be rewritten would not be an
 * audit trail, so the contract offers no update or delete. The
 * framework's own bridge calls {@link #append(HistoryRecord)} once per
 * committed write to an audited entity; each persistence backend
 * supplies the implementation that actually stores the revision.
 * </p>
 *
 * <p>
 * Appending happens after the originating transaction commits, so a
 * write that later rolls back leaves no revision behind — the trail
 * records what happened, never what was merely attempted.
 * </p>
 *
 * {@snippet :
 * HistoryWriterPort writer = ...;
 *
 * writer.append(HistoryRecord.of("Order", orderId.toString(), 2, EventType.UPDATED, "alice", Instant.now(),
 *     tenantId, Map.of("reference", "ORD-1002")));
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryRecord
 * @see    HistoryPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface HistoryWriterPort {

    /**
     * Appends one recorded revision to the entity's trail.
     *
     * @param record the revision to record, never {@code null}.
     */
    void append(HistoryRecord record);
}
