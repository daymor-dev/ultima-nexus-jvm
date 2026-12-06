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

import org.jspecify.annotations.Nullable;

/**
 * The record of what an erasure erased, and what it lawfully did not.
 *
 * <p>
 * An erasure is an act a controller must be able to account for afterwards.
 * The report is that account: which entities were erased and how, which
 * were withheld and under what legal hold, who requested it, and when it
 * ran. It is returned to the caller and is the artefact worth persisting —
 * the erased data itself is, by then, gone.
 * </p>
 *
 * <p>
 * The distinction between {@link #erased()} and {@link #withheld()} is the
 * point of the report. A regulator asking why a record survived an erasure
 * request needs to see a stated lawful basis; without the withheld list,
 * surviving data is indistinguishable from data the controller simply
 * failed to delete.
 * </p>
 *
 * {@snippet :
 * ErasureReport report = subjectDataPort.erase(subject, ErasureStrategy.ANONYMIZE);
 *
 * if (report.isPartial()) {
 *
 *     // Some data survives under a stated obligation — the subject must be told which, and why.
 *     notifySubjectOfPartialErasure(report.withheld());
 * }
 * }
 *
 * @param  subject  the data subject erased, never {@code null}.
 * @param  erasedAt the instant the erasure ran, never {@code null}.
 * @param  erasedBy the principal that requested it, or {@code null} when
 *                  it ran outside an authenticated context.
 * @param  erased   what was erased, per entity — order-stable and
 *                  unmodifiable.
 * @param  withheld what was lawfully retained instead — order-stable and
 *                  unmodifiable, empty when the erasure was complete.
 * @author          Malcolm Rozé
 * @see             SubjectDataPort
 * @see             LegalHold
 * @since           0.9.0
 */
public record ErasureReport(
    SubjectRef subject, Instant erasedAt, @Nullable String erasedBy, List<ErasedEntity> erased,
    List<LegalHold> withheld) {

    /**
     * Creates an erasure report, rejecting a {@code null} subject or
     * instant and defensively copying both lists.
     *
     * @param subject  the erased data subject.
     * @param erasedAt the instant the erasure ran.
     * @param erasedBy the requesting principal, or {@code null}.
     * @param erased   what was erased.
     * @param withheld what was lawfully retained.
     */
    public ErasureReport {

        Objects.requireNonNull(subject, "subject");
        Objects.requireNonNull(erasedAt, "erasedAt");
        Objects.requireNonNull(erased, "erased");
        Objects.requireNonNull(withheld, "withheld");
        erased = Collections.unmodifiableList(new ArrayList<>(erased));
        withheld = Collections.unmodifiableList(new ArrayList<>(withheld));
    }

    /**
     * Creates a report for an erasure that completed in full.
     *
     * @param  subject  the erased data subject.
     * @param  erasedAt the instant the erasure ran.
     * @param  erasedBy the requesting principal, or {@code null}.
     * @param  erased   what was erased.
     * @return          the report, withholding nothing.
     */
    public static ErasureReport complete(
        final SubjectRef subject, final Instant erasedAt, final @Nullable String erasedBy,
        final List<ErasedEntity> erased) {

        return new ErasureReport(subject, erasedAt, erasedBy, erased, List.of());
    }

    /**
     * Creates a report for an erasure a legal hold restricted.
     *
     * @param  subject  the erased data subject.
     * @param  erasedAt the instant the erasure ran.
     * @param  erasedBy the requesting principal, or {@code null}.
     * @param  erased   what was erased.
     * @param  withheld what was lawfully retained.
     * @return          the report.
     */
    public static ErasureReport partial(
        final SubjectRef subject, final Instant erasedAt, final @Nullable String erasedBy,
        final List<ErasedEntity> erased, final List<LegalHold> withheld) {

        return new ErasureReport(subject, erasedAt, erasedBy, erased, withheld);
    }

    /**
     * Returns whether a legal hold kept some of the subject's data.
     *
     * <p>
     * A partial erasure obliges the controller to tell the subject what
     * was retained and why, so this is the condition that branches an
     * application's response — not an error, but not a completed request
     * either.
     * </p>
     *
     * @return {@code true} when anything was withheld.
     */
    public boolean isPartial() {

        return !withheld.isEmpty();
    }

    /**
     * Returns the total number of rows erased across every entity.
     *
     * @return the summed row count.
     */
    public long totalRowsErased() {

        return erased.stream().mapToLong(ErasedEntity::rowCount).sum();
    }
}
