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

import java.util.UUID;

import org.jspecify.annotations.Nullable;

/**
 * A tracked execution of an asynchronous operation.
 *
 * <p>
 * When a long-running operation is invoked asynchronously, the framework
 * registers a job in this state, dispatches the operation on its managed
 * executor, and returns {@code 202 Accepted} with a {@code Location}
 * pointing at the job's status resource. The job carries its
 * {@link AsyncJobStatus}, the operation's {@code result} once it succeeds,
 * and an {@code error} message once it fails. The transitions are the
 * responsibility of the dispatcher; this record is an immutable snapshot.
 * </p>
 *
 * {@snippet :
 *
 * AsyncJob pending = AsyncJob.pending(UUID.randomUUID());
 *
 * AsyncJob done = pending.succeeded(result);
 * }
 *
 * @param  id     the job identifier, surfaced in the {@code Location} URI
 * @param  status the current lifecycle state
 * @param  result the operation's result when {@link AsyncJobStatus#SUCCEEDED},
 *                otherwise {@code null}
 * @param  error  the failure message when {@link AsyncJobStatus#FAILED},
 *                otherwise {@code null}
 * @author        Malcolm Rozé
 * @see           AsyncJobStatus
 * @since         0.9.0
 */
public record AsyncJob(UUID id, AsyncJobStatus status, @Nullable Object result, @Nullable String error) {

    /**
     * Creates a freshly registered {@link AsyncJobStatus#PENDING} job.
     *
     * @param  id the job identifier.
     * @return    the pending job.
     */
    public static AsyncJob pending(final UUID id) {

        return new AsyncJob(id, AsyncJobStatus.PENDING, null, null);
    }

    /**
     * Returns a copy of this job in the {@link AsyncJobStatus#RUNNING}
     * state.
     *
     * @return the running job.
     */
    public AsyncJob running() {

        return new AsyncJob(id, AsyncJobStatus.RUNNING, null, null);
    }

    /**
     * Returns a copy of this job in the {@link AsyncJobStatus#SUCCEEDED}
     * state carrying the operation's result.
     *
     * @param  value the operation's result.
     * @return       the succeeded job.
     */
    public AsyncJob succeeded(@Nullable final Object value) {

        return new AsyncJob(id, AsyncJobStatus.SUCCEEDED, value, null);
    }

    /**
     * Returns a copy of this job in the {@link AsyncJobStatus#FAILED}
     * state carrying the failure message.
     *
     * @param  message the failure message.
     * @return         the failed job.
     */
    public AsyncJob failed(final String message) {

        return new AsyncJob(id, AsyncJobStatus.FAILED, null, message);
    }
}
