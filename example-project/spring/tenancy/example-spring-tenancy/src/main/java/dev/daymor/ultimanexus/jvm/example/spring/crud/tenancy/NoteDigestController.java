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
import java.util.UUID;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobQueuePort;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;

/**
 * Asks for a note's digest in the background and reads where it stands, as the requesting tenant.
 *
 * <p>
 * The job is recorded under the request's tenant with nothing passed for it, and the job's status is answered only
 * to that tenant: another tenant reading it gets {@code 404}.
 * </p>
 *
 * <p>
 * Like every application REST controller it mounts under the API prefix ({@code ultima-nexus.web.api-prefix},
 * {@code /api} by default), so the digest is asked for with {@code POST /api/note-digests/{noteId}}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
@RequestMapping("/note-digests")
public class NoteDigestController {

    /** The queue the digests are enqueued in and read from. */
    private final JobQueuePort jobQueue;

    /** What each digest saw. */
    private final NoteDigests digests;

    /**
     * Creates the controller.
     *
     * @param jobQueue the queue the digests are enqueued in and read from.
     * @param digests  what each digest saw.
     */
    public NoteDigestController(final JobQueuePort jobQueue, final NoteDigests digests) {

        this.jobQueue = jobQueue;
        this.digests = digests;
    }

    /**
     * Asks for the digest of a note.
     *
     * @param  noteId the note.
     * @return        the recorded job's identifier.
     */
    @PostMapping("/{noteId}")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Map<String, String> digest(@PathVariable final UUID noteId) {

        final Job job = jobQueue.enqueue(JobRequest.of(NoteDigestJob.KIND, noteId.toString(), noteId.toString()));

        return Map.of("jobId", job.id());
    }

    /**
     * Reads a digest job of the caller's tenant: where it stands and, once it ran, the words it counted.
     *
     * @param  jobId the digest's job.
     * @return       the job's state and words, or {@code 404} when the caller's tenant has no such job.
     */
    @GetMapping("/jobs/{jobId}")
    public ResponseEntity<Map<String, Object>> job(@PathVariable final String jobId) {

        return jobQueue.find(jobId)
            .map(job -> ResponseEntity.ok(Map.<String, Object>of("state", job.state().name(), "words",
                digests.of(job.id()).map(NoteDigests.Digest::words).orElse(NoteDigests.NOT_FOUND))))
            .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
