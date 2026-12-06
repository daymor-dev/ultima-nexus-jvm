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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * A read-only snapshot of recent saga executions, for rendering.
 *
 * <p>
 * When a business transaction did not take effect, the questions are
 * always the same: which sagas ran, which step stopped them, and whether
 * anything was left half-applied. This snapshot answers all three from
 * the durable log, in a form both frontend renderers can display without
 * either knowing what a saga is.
 * </p>
 *
 * <p>
 * It is taken per request rather than cached, because a page whose whole
 * purpose is showing what is happening right now would be actively
 * misleading if it answered from a stale copy.
 * </p>
 *
 * {@snippet :
 *
 * SagaStatusView view = SagaStatusView.of(log, 20);
 *
 * long needingAttention = view.needingAttention();
 * }
 *
 * @param  executions the recent executions, newest first.
 * @author            Malcolm Rozé
 * @see               SagaLogPort
 * @since             0.9.0
 */
public record SagaStatusView(List<Entry> executions) {

    /** How many executions the page lists when not told otherwise. */
    public static final int DEFAULT_LIMIT = 20;

    /** The name of the status component, for null checks. */
    private static final String STATUS = "status";

    /** The name of the record parameter, for null checks. */
    private static final String RECORD = "record";

    /**
     * Creates a snapshot.
     *
     * @param executions the recent executions, never {@code null}.
     */
    public SagaStatusView {

        Objects.requireNonNull(executions, "executions");
        executions = Collections.unmodifiableList(new ArrayList<>(executions));
    }

    /**
     * Takes a snapshot of the most recent executions in the log.
     *
     * @param  log   where executions are recorded, never {@code null}.
     * @param  limit the greatest number of executions to include.
     * @return       the snapshot, never {@code null}.
     */
    public static SagaStatusView of(final SagaLogPort log, final int limit) {

        Objects.requireNonNull(log, "log");
        return new SagaStatusView(log.findRecent(limit).stream().map(Entry::of).toList());
    }

    /**
     * Returns how many listed executions left the system inconsistent.
     *
     * <p>
     * The number worth surfacing: every other outcome, including an
     * ordinary business failure that compensated cleanly, needs no
     * attention.
     * </p>
     *
     * @return the count of executions whose compensation failed.
     */
    public long needingAttention() {

        return executions.stream().filter(entry -> !entry.consistent()).count();
    }

    /**
     * Describes an execution's consistency in words a reader can act
     * on.
     *
     * <p>
     * Lives on the neutral snapshot so both frontend renderers say the
     * same thing about the same execution.
     * </p>
     *
     * @param  entry the execution to describe, never {@code null}.
     * @return       the description, never {@code null}.
     */
    public static String describeConsistency(final Entry entry) {

        Objects.requireNonNull(entry, "entry");

        if (entry.consistent()) {

            return "Consistent";
        }
        return "Needs attention";
    }

    /**
     * One saga execution, as the page shows it.
     *
     * @param  sagaId     the execution's id.
     * @param  sagaName   the saga's name.
     * @param  status     how it ended, or that it is still running.
     * @param  consistent whether it left the system consistent.
     * @param  steps      the per-step outcomes, in execution order.
     * @param  failedStep the step that stopped it, or empty when none
     *                    did.
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    public record Entry(
        String sagaId, String sagaName, String status, boolean consistent, List<StepEntry> steps, String failedStep) {

        /**
         * Creates an entry.
         *
         * @param sagaId     the execution id, never {@code null}.
         * @param sagaName   the saga's name, never {@code null}.
         * @param status     the status name, never {@code null}.
         * @param consistent whether the system is consistent.
         * @param steps      the per-step outcomes, never {@code null}.
         * @param failedStep the failed step's name, never {@code null};
         *                   empty when none failed.
         */
        public Entry {

            Objects.requireNonNull(sagaId, "sagaId");
            Objects.requireNonNull(sagaName, "sagaName");
            Objects.requireNonNull(status, STATUS);
            Objects.requireNonNull(steps, "steps");
            Objects.requireNonNull(failedStep, "failedStep");
            steps = Collections.unmodifiableList(new ArrayList<>(steps));
        }

        /**
         * Renders one stored record as a page entry.
         *
         * @param  record the stored execution, never {@code null}.
         * @return        the entry, never {@code null}.
         */
        public static Entry of(final SagaRecord record) {

            Objects.requireNonNull(record, RECORD);
            return new Entry(record.sagaId(), record.sagaName(), record.status().name(), record.status().isConsistent(),
                record.steps().stream().map(StepEntry::of).toList(),
                record.failedStep().map(SagaStepRecord::name).orElse(""));
        }
    }

    /**
     * One step of one execution, as the page shows it.
     *
     * @param  name    the step's name.
     * @param  kind    how the step behaves on failure.
     * @param  status  what happened to it.
     * @param  failure the failure message, or empty when it did not
     *                 fail.
     * @author         Malcolm Rozé
     * @since          0.9.0
     */
    public record StepEntry(String name, String kind, String status, String failure) {

        /**
         * Creates a step entry.
         *
         * @param name    the step's name, never {@code null}.
         * @param kind    the step's kind, never {@code null}.
         * @param status  the step's status, never {@code null}.
         * @param failure the failure message, never {@code null}; empty
         *                when the step did not fail.
         */
        public StepEntry {

            Objects.requireNonNull(name, "name");
            Objects.requireNonNull(kind, "kind");
            Objects.requireNonNull(status, STATUS);
            Objects.requireNonNull(failure, "failure");
        }

        /**
         * Renders one stored step record as a page entry.
         *
         * @param  record the stored step, never {@code null}.
         * @return        the entry, never {@code null}.
         */
        public static StepEntry of(final SagaStepRecord record) {

            Objects.requireNonNull(record, RECORD);
            return new StepEntry(record.name(), record.kind().name(), record.status().name(),
                record.failureIfAny().orElse(""));
        }
    }
}
