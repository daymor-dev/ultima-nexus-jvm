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

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import dev.daymor.ultimanexus.jvm.application.contract.async.AsyncJob;

/**
 * In-memory {@link AsyncJobStore} backed by a bounded
 * {@link ConcurrentHashMap}, the default store for a single-node
 * deployment.
 *
 * <p>
 * The map is capped at a configurable size; once full, the oldest entry by
 * insertion order is evicted to make room. State is per-process — a
 * multi-node deployment that load-balances the poll request to a different
 * node should use the Redis-backed store instead.
 * </p>
 *
 * {@snippet :
 * AsyncJobStore store = new InMemoryAsyncJobStore(10_000);
 * store.save(AsyncJob.pending(id));
 * }
 *
 * @author Malcolm Rozé
 * @see    AsyncJobStore
 * @since  0.9.0
 */
public final class InMemoryAsyncJobStore implements AsyncJobStore {

    /** The backing map, capped at {@link #maxEntries}. */
    private final Map<UUID, AsyncJob> jobs = new ConcurrentHashMap<>();

    /** The maximum number of jobs retained before the oldest is evicted. */
    private final int maxEntries;

    /**
     * Creates a store retaining at most {@code maxEntries} jobs.
     *
     * @param maxEntries the retention cap.
     */
    public InMemoryAsyncJobStore(final int maxEntries) {

        this.maxEntries = maxEntries;
    }

    @Override
    public void save(final AsyncJob job) {

        if (jobs.size() >= maxEntries && !jobs.containsKey(job.id())) {

            jobs.keySet().stream().findFirst().ifPresent(jobs::remove);
        }
        jobs.put(job.id(), job);
    }

    @Override
    public Optional<AsyncJob> find(final UUID id) {

        return Optional.ofNullable(jobs.get(id));
    }
}
