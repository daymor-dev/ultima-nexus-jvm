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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

/**
 * What each note digest saw, by job: the tenant it ran under and the words of the note it found.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class NoteDigests {

    /** The word count of a digest that found no note in its tenant. */
    public static final int NOT_FOUND = -1;

    /** The digests, by job id. */
    private final Map<String, Digest> byJob = new ConcurrentHashMap<>();

    /**
     * Records what a digest saw.
     *
     * @param jobId  the digest's job.
     * @param digest what it saw.
     */
    public void record(final String jobId, final Digest digest) {

        byJob.put(jobId, digest);
    }

    /**
     * Returns what a digest saw.
     *
     * @param  jobId the digest's job.
     * @return       what it saw, empty while it has not run.
     */
    public Optional<Digest> of(final String jobId) {

        return Optional.ofNullable(byJob.get(jobId));
    }

    /**
     * What one digest saw.
     *
     * @param tenant the tenant the digest ran under, {@code null} for none.
     * @param words  the words of the note, {@link #NOT_FOUND} when its tenant has no such note.
     */
    public record Digest(@Nullable String tenant, int words) {}
}
