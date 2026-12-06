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

package dev.daymor.ultimanexus.jvm.application.contract.event;

/**
 * The transaction boundary at which a published {@link EntityEvent}
 * should be delivered to its consumers.
 *
 * <p>
 * The event is always published from inside the open write
 * transaction; this phase tells the delivery mechanism when to
 * dispatch it relative to that transaction's outcome. The default
 * across the framework is {@link #AFTER_COMMIT}, which guarantees
 * consumers only observe changes that actually persisted — an event
 * never fires for a write the database rolled back.
 * </p>
 *
 * {@snippet :
 *
 * EventPhase phase = EventPhase.AFTER_COMMIT;
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityEvent
 * @since  0.9.0
 */
public enum EventPhase {

    /**
     * Deliver after the write transaction commits successfully. The
     * safe default — consumers never see a change that did not
     * persist.
     */
    AFTER_COMMIT,

    /**
     * Deliver just before the write transaction commits, while it can
     * still be rolled back. Use only when the consumer must veto or
     * augment the commit.
     */
    BEFORE_COMMIT,

    /**
     * Deliver after the write transaction rolls back. Use to react to
     * a failed write.
     */
    AFTER_ROLLBACK,

    /**
     * Deliver after the write transaction completes, regardless of
     * commit or rollback outcome.
     */
    AFTER_COMPLETION
}
