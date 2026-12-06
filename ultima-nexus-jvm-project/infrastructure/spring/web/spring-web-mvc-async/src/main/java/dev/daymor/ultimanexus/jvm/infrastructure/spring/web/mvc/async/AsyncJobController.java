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

import java.util.UUID;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.application.contract.async.AsyncJob;

/**
 * Exposes the status resource an asynchronous operation's
 * {@code 202 Accepted} response points at.
 *
 * <p>
 * The base path is the configurable {@code ultima-nexus.async.jobs-path}
 * (default {@code /async/jobs}); a client polls {@code GET <path>/{jobId}}
 * until the returned {@link AsyncJob} reaches a terminal state. An unknown
 * (or evicted) job yields {@code 404 Not Found}.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AsyncJobStore
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.async.jobs-path:/async/jobs}")
public class AsyncJobController {

    /** The store the job state is read from. */
    private final AsyncJobStore store;

    /**
     * Creates the controller reading from the given store.
     *
     * @param store the job store.
     */
    public AsyncJobController(final AsyncJobStore store) {

        this.store = store;
    }

    /**
     * Returns the status of the job, or {@code 404} when it is unknown.
     *
     * @param  jobId the job identifier from the {@code Location} URI.
     * @return       the job, or {@code 404 Not Found}.
     */
    @GetMapping("/{jobId}")
    public ResponseEntity<AsyncJob> findJob(@PathVariable final UUID jobId) {

        return store.find(jobId).map(ResponseEntity::ok).orElseGet(() -> ResponseEntity.notFound().build());
    }
}
