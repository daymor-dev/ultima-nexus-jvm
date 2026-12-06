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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;

/**
 * What a run-now request ended with, before it is mapped to a status.
 *
 * @param  status  the kind of result.
 * @param  run     the run, only for {@link Status#COMPLETED}.
 * @param  ref     the reference to follow the run, for {@link Status#COMPLETED}, {@link Status#TIMED_OUT} and
 *                 {@link Status#STARTED}.
 * @param  started the answer of {@link Status#STARTED}.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record RunResult(Status status, @Nullable RunView run, @Nullable RunRef ref, @Nullable RunStartedView started) {

    /**
     * The kinds of result.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Status {

        /** The schedule ran; the run may have succeeded or failed. */
        COMPLETED,

        /** The schedule is running, here or through its own cadence. */
        RUNNING,

        /** Another instance owns the schedule. */
        NOT_OWNED,

        /** The run was started and goes on; nothing waited for it. */
        STARTED,

        /** The run is still going after the wait. */
        TIMED_OUT,

        /** No schedule has the name. */
        NOT_FOUND,

        /** The name is not acceptable. */
        INVALID_NAME,

        /** The run could not be started or ended abnormally. */
        ERROR
    }

    /**
     * A result without a run.
     *
     * @param  status the kind of result.
     * @return        the result.
     */
    static RunResult of(final Status status) {

        return new RunResult(status, null, null, null);
    }
}
