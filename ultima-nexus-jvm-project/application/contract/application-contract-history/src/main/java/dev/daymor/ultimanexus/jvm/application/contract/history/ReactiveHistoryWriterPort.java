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

import java.util.concurrent.Flow;

/**
 * The reactive inbound seam a recorded revision is appended through,
 * without blocking the event loop.
 *
 * <p>
 * The reactive peer of {@link HistoryWriterPort}, and append-only for the
 * same structural reason: an audit trail that could be rewritten would not
 * be an audit trail, so the contract offers no update or delete. The
 * framework's reactive recording bridge subscribes {@link #append(HistoryRecord)}
 * once per committed write to an audited entity, as part of the reactive
 * transaction's commit, so a write that later rolls back leaves no revision
 * behind.
 * </p>
 *
 * {@snippet :
 * ReactiveHistoryWriterPort writer = ...;
 *
 * Flow.Publisher<Void> appended = writer.append(revision);
 * }
 *
 * @author Malcolm Rozé
 * @see    HistoryWriterPort
 * @see    HistoryRecord
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveHistoryWriterPort {

    /**
     * Appends one recorded revision to the entity's trail reactively.
     *
     * @param  record the revision to record, never {@code null}.
     * @return        a publisher completing when the revision is durably
     *                appended.
     */
    Flow.Publisher<Void> append(HistoryRecord record);
}
