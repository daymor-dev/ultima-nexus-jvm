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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.transaction.annotation.Transactional;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasedEntity;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHold;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHoldPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectErasureListener;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectExport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

/**
 * Answers a data subject's access and erasure requests across every entity
 * that holds their data.
 *
 * <p>
 * Drives the generated {@link SubjectDataContribution} beans: an export
 * reads each in turn, and an erasure clears each in graph order — furthest
 * from the subject first, so a row is cleared before the row it references
 * and a hard delete never fails on the constraint between them.
 * </p>
 *
 * <p>
 * Legal holds are consulted before anything is cleared. An entity under a
 * hold is skipped and reported with the reason the application gave, rather
 * than silently left behind: the difference between lawful retention and a
 * failure to erase is exactly what a controller must be able to demonstrate.
 * </p>
 *
 * <p>
 * The erasure runs in one transaction. A partial erasure would leave the
 * subject's data in a state neither the controller nor the subject could
 * describe, and the report would name rows that were not in fact cleared.
 * The transaction joins the caller's when there is one (the default
 * propagation), so an application erasing the subject inside its own
 * transaction — owned data and session tokens alongside — commits or rolls
 * back as one. The application's {@link SubjectErasureListener} guards and
 * hooks run inside it for the same reason.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    SubjectDataPort
 * @see    LegalHoldPort
 * @since  0.9.0
 */
public class SubjectErasureOrchestrator implements SubjectDataPort {

    /** The per-entity contributions, furthest from the subject first. */
    private final List<SubjectDataContribution> contributions;

    /** The optional collaborators an erasure consults. */
    private final PrivacySupportPorts support;

    /** The clock the erasure and export instants are read from. */
    private final Clock clock;

    /**
     * Creates an orchestrator over the supplied contributions.
     *
     * @param contributions the per-entity contributions.
     * @param support       the optional collaborators.
     * @param clock         the clock instants are read from.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The support ports and clock are shared singleton collaborators supplied by the container; "
            + "the contributions list is copied into an immutable one by the constructor itself.")
    public SubjectErasureOrchestrator(
        final List<SubjectDataContribution> contributions, final PrivacySupportPorts support, final Clock clock) {

        this.contributions = contributions.stream()
            .sorted(Comparator.comparingInt(SubjectDataContribution::erasureOrder).reversed())
            .toList();
        this.support = support;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public SubjectExport export(final SubjectRef subject) {

        final List<SubjectRecord> records = new ArrayList<>();

        for (final SubjectDataContribution contribution: readOrder()) {

            records.addAll(contribution.read(subject));
        }
        return SubjectExport.of(subject, clock.instant(), records);
    }

    @Override
    @Transactional
    public ErasureReport erase(final SubjectRef subject, final ErasureStrategy strategy) {

        // First, so a refusal leaves nothing changed: the guards decide before any row is touched.
        support.beforeErase(subject, strategy);
        final Instant erasedAt = clock.instant();
        final List<LegalHold> holds = support.applicableHolds(subject, erasedAt);
        final Set<String> heldTypes = holds.stream().map(LegalHold::entityType).collect(Collectors.toUnmodifiableSet());
        final List<ErasedEntity> erased = eraseUnheld(subject, strategy, heldTypes);

        if (heldTypes.isEmpty()) {

            // A held entity's trail is the evidence its retention is lawful; clearing the subject's revisions
            // wholesale would erase that alongside the rest.
            support.eraseTrail(subject);
        }

        if (strategy == ErasureStrategy.CRYPTO_SHRED) {

            support.destroyKey(subject);
        }

        final ErasureReport report = reportOf(subject, erasedAt, erased, holds);
        // Inside the same transaction as the erasure above, which joins the caller's: a hook that fails rolls the
        // whole erasure back instead of leaving the data gone and the follow-up work undone.
        support.afterErase(subject, strategy, report);
        return report;
    }

    private ErasureReport reportOf(
        final SubjectRef subject, final Instant erasedAt, final List<ErasedEntity> erased,
        final List<LegalHold> holds) {

        if (holds.isEmpty()) {

            return ErasureReport.complete(subject, erasedAt, support.currentPrincipal(), erased);
        }
        return ErasureReport.partial(subject, erasedAt, support.currentPrincipal(), erased, holds);
    }

    /**
     * Returns the entity types this orchestrator can answer for, in the
     * order an erasure clears them.
     *
     * @return the entity types, furthest from the subject first.
     */
    public List<String> erasableEntityTypes() {

        return contributions.stream().map(SubjectDataContribution::entityType).toList();
    }

    /**
     * Returns whether the application can crypto-shred a subject.
     *
     * @return {@code true} when a key store is available.
     */
    public boolean supportsCryptoShred() {

        return support.supportsCryptoShred();
    }

    private List<SubjectDataContribution> readOrder() {

        return contributions.stream().sorted(Comparator.comparingInt(SubjectDataContribution::erasureOrder)).toList();
    }

    private List<ErasedEntity> eraseUnheld(
        final SubjectRef subject, final ErasureStrategy strategy, final Set<String> heldTypes) {

        final List<ErasedEntity> erased = new ArrayList<>();

        for (final SubjectDataContribution contribution: contributions) {

            if (heldTypes.contains(contribution.entityType())) {

                continue;
            }
            final long rows = contribution.erase(subject, strategy);

            if (rows > 0) {

                erased.add(ErasedEntity.of(contribution.entityType(), rows, strategy));
            }
        }
        return erased;
    }
}
