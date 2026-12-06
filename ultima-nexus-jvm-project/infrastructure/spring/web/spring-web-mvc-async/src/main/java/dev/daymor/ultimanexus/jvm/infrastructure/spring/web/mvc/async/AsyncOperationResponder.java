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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async;

import java.net.URI;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.http.ResponseEntity;

import dev.daymor.ultimanexus.jvm.application.contract.async.AsyncJob;

/**
 * Registers and dispatches an asynchronous operation, building the
 * {@code 202 Accepted} response a generated controller returns.
 *
 * <p>
 * A generated async controller method delegates here: {@link #poll(Supplier)}
 * registers a pending job, hands the invocation to the
 * {@link AsyncOperationDispatcher}, and returns {@code 202 Accepted} with a
 * {@code Location} header pointing at the job-status resource under the
 * configured jobs path; {@link #fireAndForget(Supplier)} dispatches without
 * tracking. Holding the jobs-path here keeps the generated controller free
 * of the configuration and the {@code Location} construction. Taking a bare
 * {@link Supplier}, the same responder serves business actions and
 * long-running CRUD or bulk operations alike.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AsyncOperationDispatcher
 * @since  0.9.0
 */
public class AsyncOperationResponder {

    /** The dispatcher running the operation on the managed executor. */
    private final AsyncOperationDispatcher dispatcher;

    /** The job store the pending job is registered in. */
    private final AsyncJobStore store;

    /** The base path of the job-status resource, without a trailing slash. */
    private final String jobsPath;

    /**
     * Creates a responder bound to the dispatcher, store, and jobs path.
     *
     * @param dispatcher the async dispatcher.
     * @param store      the job store.
     * @param jobsPath   the configured job-status base path.
     */
    public AsyncOperationResponder(
        final AsyncOperationDispatcher dispatcher, final AsyncJobStore store, final String jobsPath) {

        this.dispatcher = dispatcher;
        this.store = store;
        this.jobsPath = jobsPath;
    }

    /**
     * Registers a job, dispatches the operation, and returns
     * {@code 202 Accepted} with a {@code Location} pointing at the job.
     *
     * @param  operation the operation invocation.
     * @return           the 202 response with a {@code Location} header.
     */
    public ResponseEntity<Void> poll(final Supplier<?> operation) {

        final UUID jobId = UUID.randomUUID();
        store.save(AsyncJob.pending(jobId));
        dispatcher.dispatch(jobId, operation);
        return ResponseEntity.accepted().location(URI.create(jobsPath + "/" + jobId)).build();
    }

    /**
     * Dispatches the operation without tracking and returns
     * {@code 202 Accepted} with no {@code Location}.
     *
     * @param  operation the operation invocation.
     * @return           the 202 response.
     */
    public ResponseEntity<Void> fireAndForget(final Supplier<?> operation) {

        dispatcher.dispatch(UUID.randomUUID(), operation);
        return ResponseEntity.accepted().build();
    }
}
