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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Everything an application holds about one data subject.
 *
 * <p>
 * A subject export answers a right-of-access request: every row carrying
 * the subject's personal data, from every entity that references them,
 * collected in one document. It is produced in a structured,
 * machine-readable shape so that it also satisfies a portability request —
 * the person can take it elsewhere, not merely read it.
 * </p>
 *
 * <p>
 * The {@code generatedAt} instant records when the snapshot was taken. An
 * export is a point-in-time answer: the application keeps running while it
 * is produced, and a request answered a week later legitimately differs.
 * </p>
 *
 * {@snippet :
 * SubjectExport export = subjectDataPort.export(SubjectRef.of("Customer", customerId.toString()));
 *
 * for (SubjectRecord record: export.records()) {
 *
 *     renderSection(record.entityType(), record.values());
 * }
 * }
 *
 * @param  subject     the data subject this export answers for, never
 *                     {@code null}.
 * @param  generatedAt the instant the snapshot was taken, never
 *                     {@code null}.
 * @param  records     the subject's rows across every referencing entity —
 *                     order-stable and unmodifiable, empty when the
 *                     application holds nothing about them.
 * @author             Malcolm Rozé
 * @see                SubjectDataPort
 * @see                SubjectRecord
 * @since              0.9.0
 */
public record SubjectExport(SubjectRef subject, Instant generatedAt, List<SubjectRecord> records) {

    /**
     * Creates a subject export, rejecting a {@code null} subject or
     * instant and defensively copying the records.
     *
     * @param subject     the data subject.
     * @param generatedAt the snapshot instant.
     * @param records     the subject's rows.
     */
    public SubjectExport {

        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(generatedAt, "generatedAt");
        Objects.requireNonNull(records, "records");
        records = Collections.unmodifiableList(new ArrayList<>(records));
    }

    /**
     * Creates a subject export.
     *
     * @param  subject     the data subject.
     * @param  generatedAt the snapshot instant.
     * @param  records     the subject's rows.
     * @return             the subject export.
     */
    public static
        SubjectExport of(final SubjectRef subject, final Instant generatedAt, final List<SubjectRecord> records) {

        return new SubjectExport(subject, generatedAt, records);
    }

    /**
     * Creates an empty export — the honest answer when the application
     * holds nothing about the subject.
     *
     * @param  subject     the data subject.
     * @param  generatedAt the snapshot instant.
     * @return             the export, carrying no records.
     */
    public static SubjectExport empty(final SubjectRef subject, final Instant generatedAt) {

        return new SubjectExport(subject, generatedAt, List.of());
    }

    /**
     * Returns whether the application holds no data about the subject.
     *
     * @return {@code true} when the export carries no records.
     */
    public boolean isEmpty() {

        return records.isEmpty();
    }
}
