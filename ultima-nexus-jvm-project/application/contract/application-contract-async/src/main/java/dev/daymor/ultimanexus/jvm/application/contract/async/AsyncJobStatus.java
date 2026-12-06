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

package dev.daymor.ultimanexus.jvm.application.contract.async;

/**
 * The lifecycle state of an asynchronous operation job.
 *
 * <p>
 * A long-running operation invoked asynchronously is dispatched on the
 * framework's managed executor and tracked as an {@link AsyncJob}. The job
 * moves {@code PENDING → RUNNING → SUCCEEDED} on success, or
 * {@code PENDING → RUNNING → FAILED} when the operation throws. A client
 * that received the {@code 202 Accepted} response polls the job's status
 * resource until it reaches a terminal state.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AsyncJob
 * @since  0.9.0
 */
public enum AsyncJobStatus {

    /** The job is registered but has not started executing. */
    PENDING,

    /** The job is executing on the managed executor. */
    RUNNING,

    /** The job completed successfully; its result is available. */
    SUCCEEDED,

    /** The job failed; its error message is available. */
    FAILED
}
