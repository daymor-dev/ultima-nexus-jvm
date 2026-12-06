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
 * What a producer asks to be done in the background.
 *
 * <p>
 * The {@code key} names the subject the job is about — a track, an account, a
 * document. Jobs of one kind with the same key run one at a time, oldest
 * first, a client lists a subject's jobs by it, and under
 * {@link JobKeyPolicy#REPLACE} a newer job for it cancels older ones still
 * waiting.
 * </p>
 *
 * <p>
 * The optional {@code dedupeKey} makes enqueuing idempotent: a second request
 * of the same kind with the same dedupe key returns the job already recorded
 * instead of creating another, so a producer that retries after a timeout, or
 * two instances reconciling the same data, create each job once. The
 * {@code payload} is opaque text the handler reads — typically a small JSON
 * document or an identifier.
 * </p>
 *
 * <p>
 * The optional {@code startAfter} holds the job back: it is not claimed
 * before that instant, for work that must wait for a known moment such as a
 * quota reset. Without it the job is due at once.
 * </p>
 *
 * <p>
 * The {@code tenant} is whose job it is. A producer leaves it out: the queue
 * records the tenant the producer is bound to, and refuses a request naming
 * any other, so a producer can never hand work to another tenant. The worker
 * binds it around the handler, so the handler reads and writes that tenant's
 * rows only; a job recorded with no tenant runs with none. Keys, dedupe keys,
 * per-key ordering and replacement are each tenant's own.
 * </p>
 *
 * {@snippet :
 *
 * JobRequest request
 *     = JobRequest.of("track.transcode", trackId.toString(), fileId.toString()).withDedupeKey(fileId.toString());
 * }
 *
 * @param  kind       the kind of work, naming the handler that runs it.
 * @param  key        the subject the job is about.
 * @param  dedupeKey  what makes a repeated request the same job, or
 *                    {@code null} when every request is a new job.
 * @param  payload    the handler's input.
 * @param  startAfter the instant before which the job is not claimed, or
 *                    {@code null} when it is due at once.
 * @param  tenant     whose job it is: on a request a producer builds,
 *                    {@code null} for the producer's own; on a recorded job,
 *                    {@code null} when it was enqueued with no tenant.
 * @author            Malcolm Rozé
 * @see               JobQueuePort#enqueue(JobRequest)
 * @since             0.9.0
 */
public record JobRequest(
    String kind, String key, @Nullable String dedupeKey, String payload, @Nullable Instant startAfter,
    @Nullable String tenant) {

    /** The longest kind, key or dedupe key the store keeps. */
    public static final int MAX_IDENTIFIER_LENGTH = 200;

    /**
     * Canonical constructor enforcing storable identifiers.
     *
     * @param kind       the job kind.
     * @param key        the subject key.
     * @param dedupeKey  the idempotency key, or {@code null}.
     * @param payload    the handler's input.
     * @param startAfter the instant before which the job is not claimed, or {@code null}.
     * @param tenant     whose job it is, or {@code null}.
     */
    public JobRequest {

        requireIdentifier(kind, "kind");
        requireIdentifier(key, "key");
        Objects.requireNonNull(payload, "payload");

        if (dedupeKey != null) {

            requireIdentifier(dedupeKey, "dedupeKey");
        }

        if (tenant != null) {

            requireIdentifier(tenant, "tenant");
        }
    }

    /**
     * Returns a request with no dedupe key: every call is a new job.
     *
     * {@snippet :
     *
     * JobRequest request = JobRequest.of("report.render", reportId, "{\"format\":\"pdf\"}");
     * }
     *
     * @param  kind    the kind of work.
     * @param  key     the subject the job is about.
     * @param  payload the handler's input.
     * @return         the request.
     */
    public static JobRequest of(final String kind, final String key, final String payload) {

        return new JobRequest(kind, key, null, payload, null, null);
    }

    /**
     * Returns a copy that is recorded once per dedupe key.
     *
     * {@snippet :
     *
     * JobRequest once = JobRequest.of("track.transcode", trackId, fileId).withDedupeKey(fileId);
     * }
     *
     * @param  idempotencyKey what makes a repeated request the same job.
     * @return                the adjusted request.
     */
    public JobRequest withDedupeKey(final String idempotencyKey) {

        return new JobRequest(kind, key, idempotencyKey, payload, startAfter, tenant);
    }

    /**
     * Returns a copy that is not claimed before an instant.
     *
     * {@snippet :
     *
     * JobRequest later = JobRequest.of("ai.backfill", batchId, ids).withStartAfter(quotaResetsAt);
     * }
     *
     * @param  instant the instant before which the job is not claimed.
     * @return         the adjusted request.
     */
    public JobRequest withStartAfter(final Instant instant) {

        return new JobRequest(kind, key, dedupeKey, payload, Objects.requireNonNull(instant, "startAfter"), tenant);
    }

    /**
     * Returns a copy recorded as a given tenant's job.
     *
     * <p>
     * The queue calls it with the tenant the producer is bound to; a producer has no need to, and a request naming a
     * tenant other than the producer's own is refused.
     * </p>
     *
     * {@snippet :
     *
     * JobRequest recorded = request.underTenant(tenantContext.getCurrentTenantId());
     * }
     *
     * @param  owner the tenant, or {@code null} for none.
     * @return       the adjusted request.
     */
    public JobRequest underTenant(final @Nullable String owner) {

        return new JobRequest(kind, key, dedupeKey, payload, startAfter, owner);
    }

    static void requireIdentifier(final String value, final String name) {

        Objects.requireNonNull(value, name);

        if (value.isBlank() || value.length() > MAX_IDENTIFIER_LENGTH) {

            throw new IllegalArgumentException(
                name + " must be non-blank and at most " + MAX_IDENTIFIER_LENGTH + " characters");
        }
    }
}
