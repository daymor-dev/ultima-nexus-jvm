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

package dev.daymor.ultimanexus.jvm.application.contract.job;

import java.time.Instant;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One recorded background job and where it stands.
 *
 * <p>
 * The record a handler receives and a client reads. {@code dueAt} means one
 * thing per state: while {@link JobState#PENDING} it is the earliest a worker
 * may claim the job — which is how a retry's wait is kept — and while
 * {@link JobState#RUNNING} it is when the claim lapses and the job is handed
 * back.
 * </p>
 *
 * {@snippet :
 *
 * List<Job> jobs = jobQueue.jobs("track.transcode", trackId);
 *
 * Job newest = jobs.getFirst();
 *
 * System.out.println(newest.state() + " after " + newest.attempts() + " attempts: " + newest.lastError());
 * }
 *
 * @param  id         the job's identifier.
 * @param  request    what was asked for: kind, key, dedupe key and payload,
 *                    and whose job it is.
 * @param  state      where the job stands.
 * @param  attempts   how many times a worker has claimed it.
 * @param  lastError  why the last attempt failed, or {@code null} when none
 *                    has.
 * @param  dueAt      while pending, the earliest it may be claimed; while
 *                    running, when its claim lapses; otherwise when it
 *                    finished.
 * @param  enqueuedAt when the job was recorded.
 * @author            Malcolm Rozé
 * @see               JobQueuePort
 * @since             0.9.0
 */
public record Job(
    String id, JobRequest request, JobState state, int attempts, @Nullable String lastError, Instant dueAt,
    Instant enqueuedAt) {

    /** The longest failure reason the store keeps. */
    public static final int MAX_ERROR_LENGTH = 2000;

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param id         the job identifier.
     * @param request    what was asked for.
     * @param state      the job state.
     * @param attempts   the attempt count.
     * @param lastError  the last failure reason, or {@code null}.
     * @param dueAt      the due instant.
     * @param enqueuedAt the enqueue instant.
     */
    public Job {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(dueAt, "dueAt");
        Objects.requireNonNull(enqueuedAt, "enqueuedAt");
    }

    /**
     * Returns the kind of work.
     *
     * {@snippet :
     *
     * String kind = job.kind();
     * }
     *
     * @return the kind, naming the handler that runs it.
     */
    public String kind() {

        return request.kind();
    }

    /**
     * Returns the subject the job is about.
     *
     * {@snippet :
     *
     * UUID trackId = UUID.fromString(job.key());
     * }
     *
     * @return the key.
     */
    public String key() {

        return request.key();
    }

    /**
     * Returns the handler's input.
     *
     * {@snippet :
     *
     * UUID fileId = UUID.fromString(job.payload());
     * }
     *
     * @return the payload.
     */
    public String payload() {

        return request.payload();
    }

    /**
     * Returns the tenant the job was enqueued under, which the worker binds around its handler.
     *
     * {@snippet :
     *
     * String tenant = job.tenant();
     * }
     *
     * @return the tenant, or {@code null} when it was enqueued with none.
     */
    public @Nullable String tenant() {

        return request.tenant();
    }
}
