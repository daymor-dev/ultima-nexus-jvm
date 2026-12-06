/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

/**
 * The reasons the queue itself records on a job, as opposed to a handler's
 * failure.
 *
 * {@snippet :
 *
 * store.retryLater(claim, now, JobReason.STOPPED.text(), now);
 * }
 *
 * @author Malcolm Rozé
 * @see    JobStatement
 * @since  0.9.0
 */
public enum JobReason {

    /** A waiting job was cancelled by a newer one for the same key. */
    REPLACED("Replaced by a newer job for the same key before it started."),

    /** A running job was handed back after its lease lapsed. */
    ABANDONED(
        "The worker running this job stopped answering before it finished, most often because the "
            + "application restarted during it."),

    /** A waiting job was cancelled by a caller. */
    CANCELLED("Cancelled before it started."),

    /** A job was handed back by a worker that was stopping. */
    STOPPED("The worker stopped before this job finished, so it runs again.");

    /** The text recorded as the job's last error. */
    private final String reason;

    JobReason(final String reason) {

        this.reason = reason;
    }

    /**
     * Returns the text recorded as the job's last error.
     *
     * {@snippet :
     *
     * String text = JobReason.CANCELLED.text();
     * }
     *
     * @return the reason.
     */
    public String text() {

        return reason;
    }
}
