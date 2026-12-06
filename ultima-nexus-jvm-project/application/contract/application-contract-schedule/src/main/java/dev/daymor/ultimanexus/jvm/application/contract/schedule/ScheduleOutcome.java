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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

/**
 * How a single firing of a schedule ended.
 *
 * <p>
 * A backend records one of these per attempt, so an operator can tell a run
 * that did work from one that was deliberately passed over. {@link #SKIPPED}
 * and {@link #NOT_OWNED} are both quiet non-runs, but they mean different
 * things: the first is local overrun protection, the second is another node
 * holding the cluster lock.
 * </p>
 *
 * {@snippet :
 *
 * if (run.outcome() == ScheduleOutcome.FAILED) {
 *
 *     alert(run.scheduleName(), run.failureMessage());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    ScheduleRun
 * @since  0.9.0
 */
public enum ScheduleOutcome {

    /** The task ran to completion without throwing. */
    SUCCEEDED,

    /** The task ran and threw; the failure is carried on the run. */
    FAILED,

    /** The run was passed over because the previous one was still going. */
    SKIPPED,

    /** The run was passed over because another instance held the cluster lock for this schedule. */
    NOT_OWNED
}
