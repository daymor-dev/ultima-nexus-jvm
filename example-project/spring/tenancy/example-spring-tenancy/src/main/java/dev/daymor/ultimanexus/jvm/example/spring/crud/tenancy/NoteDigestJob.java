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

import java.time.Duration;
import java.util.UUID;

import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.job.Job;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.job.JobHandler;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

/**
 * Digests a note in the background, under the tenant that asked for the digest.
 *
 * <p>
 * The handler binds no tenant itself: the worker runs it under the tenant its job was enqueued under, so the
 * tenant-scoped repository finds the note only when it belongs to that tenant. A digest another tenant asks for of
 * this tenant's note finds nothing and digests nothing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class NoteDigestJob implements JobHandler {

    /** The kind of a digest job; the note id is its key. */
    public static final String KIND = "note.digest";

    /** The longest a digest may take. */
    private static final Duration DEADLINE = Duration.ofSeconds(30);

    /** Reads the note, confined to the job's tenant. */
    private final NoteRepository notes;

    /** The tenant the job runs under. */
    private final TenantContext tenantContext;

    /** Keeps what each digest saw. */
    private final NoteDigests digests;

    /**
     * Creates the handler.
     *
     * @param notes         reads the note, confined to the job's tenant.
     * @param tenantContext the tenant the job runs under.
     * @param digests       keeps what each digest saw.
     */
    public NoteDigestJob(final NoteRepository notes, final TenantContext tenantContext, final NoteDigests digests) {

        this.notes = notes;
        this.tenantContext = tenantContext;
        this.digests = digests;
    }

    @Override
    public JobDefinition definition() {

        return JobDefinition.of(KIND).withDeadline(DEADLINE);
    }

    @Override
    public void handle(final Job job) {

        final int words = notes.findById(UUID.fromString(job.key()))
            .map(note -> note.getText().strip().split("\\s+").length)
            .orElse(NoteDigests.NOT_FOUND);

        digests.record(job.id(), new NoteDigests.Digest(tenantContext.getCurrentTenantId(), words));
    }
}
