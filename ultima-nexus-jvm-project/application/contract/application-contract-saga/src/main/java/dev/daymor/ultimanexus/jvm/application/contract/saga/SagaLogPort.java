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

import java.util.List;
import java.util.Optional;

/**
 * Stores what a saga has done so far, so an interrupted one can be
 * finished.
 *
 * <p>
 * A saga's steps take effect in other services, which means the record of
 * which ones took effect cannot live only in the coordinator's memory: a
 * process that dies mid-saga would leave a transaction half-applied with
 * nothing left knowing about it. Writing each transition before moving on
 * is what turns that from silent corruption into a recoverable state.
 * </p>
 *
 * <p>
 * The default backend keeps records in memory, which is honest for a
 * single-instance application and for tests but survives nothing. A
 * persistent backend behind the same port makes recovery real without
 * changing a step.
 * </p>
 *
 * {@snippet :
 * SagaLogPort log = ...;
 *
 * for (SagaRecord interrupted : log.findRunning()) {
 *
 *     coordinator.resume(definitions.byName(interrupted.sagaName()), interrupted.sagaId());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SagaRecord
 * @see    SagaCoordinatorPort
 * @since  0.9.0
 */
public interface SagaLogPort {

    /**
     * Writes the record, inserting it or replacing the stored one.
     *
     * <p>
     * Called before the coordinator acts on a transition, so the log
     * never lags behind what has actually happened.
     * </p>
     *
     * @param record the record to store, never {@code null}.
     */
    void save(SagaRecord record);

    /**
     * Returns the stored record for an execution.
     *
     * @param  sagaId the execution id, never {@code null}.
     * @return        the record, or empty when the id is unknown.
     */
    Optional<SagaRecord> findById(String sagaId);

    /**
     * Returns every execution that has not reached a terminal status.
     *
     * <p>
     * After a restart these are exactly the sagas needing resumption:
     * each one stopped mid-transaction and is waiting to be finished or
     * unwound.
     * </p>
     *
     * @return the unfinished records, never {@code null}.
     */
    List<SagaRecord> findRunning();

    /**
     * Returns the most recent executions, newest first.
     *
     * <p>
     * What the saga-status page lists.
     * </p>
     *
     * @param  limit the greatest number of records to return.
     * @return       the records, never {@code null}.
     */
    List<SagaRecord> findRecent(int limit);
}
