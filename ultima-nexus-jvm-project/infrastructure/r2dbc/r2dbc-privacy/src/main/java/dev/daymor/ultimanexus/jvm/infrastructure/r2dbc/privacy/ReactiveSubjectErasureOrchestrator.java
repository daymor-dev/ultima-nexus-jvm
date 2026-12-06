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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Flow;
import java.util.stream.Collectors;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasedEntity;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHold;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.LegalHoldPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectErasureListener;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Answers a data subject's access and erasure requests without blocking.
 *
 * <p>
 * The reactive peer of the blocking orchestrator, and a genuine one: it
 * drives reactive contributions through reactive operators rather than
 * wrapping blocking work, so no step of an erasure occupies the event loop.
 * </p>
 *
 * <p>
 * The erasure runs in one reactive transaction when the application has a
 * transaction operator, joining the subscriber's transaction when there is
 * one, so an application erasing the subject inside its own transaction —
 * owned data and session tokens alongside — commits or rolls back as one.
 * The application's {@link ReactiveSubjectErasureListener} guards and hooks
 * run inside it: a guard that fails leaves nothing changed, a hook that
 * fails rolls everything back.
 * </p>
 *
 * <p>
 * The erasure runs entities furthest from the subject first, one after
 * another rather than concurrently — a row must be cleared before the row
 * it references, and running the graph in parallel would violate exactly
 * the ordering that keeps a hard delete from failing on its constraints.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ReactiveSubjectDataPort
 * @since  0.9.0
 */
public class ReactiveSubjectErasureOrchestrator implements ReactiveSubjectDataPort {

    /** The per-entity contributions, furthest from the subject first. */
    private final List<ReactiveSubjectDataContribution> contributions;

    /** Declares the data an erasure must lawfully leave behind. */
    private final @Nullable LegalHoldPort legalHolds;

    /** Destroys a subject's encryption key on a crypto-shred. */
    private final @Nullable R2dbcSubjectKeyStore keyStore;

    /** Clears a subject's recorded audit values. */
    private final @Nullable R2dbcSubjectTrailErasure trailErasure;

    /** The application's pre-erase guards and post-erase hooks, in bean order. */
    private final List<ReactiveSubjectErasureListener> listeners;

    /** Runs the erasure in a reactive transaction, joining the subscriber's; {@code null} when none is available. */
    private final @Nullable TransactionalOperator transactions;

    /** The clock the erasure and export instants are read from. */
    private final Clock clock;

    /**
     * Creates a reactive orchestrator over the supplied contributions.
     *
     * @param contributions the per-entity contributions.
     * @param legalHolds    the application's legal holds, or {@code null}.
     * @param keyStore      the key store, or {@code null}.
     * @param trailErasure  the trail eraser, or {@code null}.
     * @param listeners     the application's erasure listeners, in the order they are consulted.
     * @param transactions  the operator running the erasure in a transaction, or {@code null} for none.
     * @param clock         the clock instants are read from.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The stores, hold port and clock are shared singleton collaborators supplied by the "
            + "container; the contributions list is copied into an immutable one by the constructor itself.")
    public ReactiveSubjectErasureOrchestrator(
        final List<ReactiveSubjectDataContribution> contributions, final @Nullable LegalHoldPort legalHolds,
        final @Nullable R2dbcSubjectKeyStore keyStore, final @Nullable R2dbcSubjectTrailErasure trailErasure,
        final List<ReactiveSubjectErasureListener> listeners, final @Nullable TransactionalOperator transactions,
        final Clock clock) {

        this.contributions = contributions.stream()
            .sorted(Comparator.comparingInt(ReactiveSubjectDataContribution::erasureOrder).reversed())
            .toList();
        this.legalHolds = legalHolds;
        this.keyStore = keyStore;
        this.trailErasure = trailErasure;
        this.listeners = List.copyOf(listeners);
        this.transactions = transactions;
        this.clock = clock;
    }

    @Override
    public Flow.Publisher<SubjectRecord> export(final SubjectRef subject) {

        final List<ReactiveSubjectDataContribution> readOrder = contributions.stream()
            .sorted(Comparator.comparingInt(ReactiveSubjectDataContribution::erasureOrder))
            .toList();
        return ReactorFlow.toFlow(Flux.fromIterable(readOrder).concatMap(entity -> entity.read(subject)));
    }

    @Override
    public Flow.Publisher<ErasureReport> erase(final SubjectRef subject, final ErasureStrategy strategy) {

        final Mono<ErasureReport> erasure = beforeErase(subject, strategy).then(Mono.fromSupplier(clock::instant))
            .flatMap(erasedAt -> eraseAt(subject, strategy, erasedAt));
        return ReactorFlow.toFlow(inTransaction(erasure));
    }

    // Joins the subscriber's transaction when there is one (the operator's default propagation) and otherwise opens
    // its own, so the rows, the trail, the key and the application's hooks stand or fall together.
    private Mono<ErasureReport> inTransaction(final Mono<ErasureReport> erasure) {

        final TransactionalOperator operator = transactions;

        if (operator == null) {

            return erasure;
        }
        return operator.transactional(erasure);
    }

    private
        Mono<ErasureReport> eraseAt(final SubjectRef subject, final ErasureStrategy strategy, final Instant erasedAt) {

        final List<LegalHold> holds = applicableHolds(subject, erasedAt);
        final Set<String> heldTypes = holds.stream().map(LegalHold::entityType).collect(Collectors.toUnmodifiableSet());

        return eraseUnheld(subject, strategy, heldTypes).collectList()
            .flatMap(erased -> eraseTrail(subject, heldTypes).thenReturn(erased))
            .flatMap(erased -> destroyKey(subject, strategy).thenReturn(erased))
            .map(erased -> report(subject, erasedAt, erased, holds))
            .flatMap(report -> afterErase(subject, strategy, report).thenReturn(report));
    }

    // concatMap, not flatMap: the guards are consulted one after another in bean order, and the first refusal stops
    // the rest and, being before any row is touched, leaves nothing changed.
    private Mono<Void> beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

        return Flux.fromIterable(listeners)
            .concatMap(listener -> ReactorFlow.toFlux(listener.beforeErase(subject, strategy)))
            .then();
    }

    private
        Mono<Void> afterErase(final SubjectRef subject, final ErasureStrategy strategy, final ErasureReport report) {

        return Flux.fromIterable(listeners)
            .concatMap(listener -> ReactorFlow.toFlux(listener.afterErase(subject, strategy, report)))
            .then();
    }

    private Flux<ErasedEntity> eraseUnheld(
        final SubjectRef subject, final ErasureStrategy strategy, final Set<String> heldTypes) {

        // concatMap, not flatMap: a row must be cleared before the row it references, so the graph order the
        // constructor established has to survive into execution.
        return Flux.fromIterable(contributions)
            .filter(entity -> !heldTypes.contains(entity.entityType()))
            .concatMap(entity -> entity.erase(subject, strategy)
                .filter(rows -> rows > 0)
                .map(rows -> ErasedEntity.of(entity.entityType(), rows, strategy)));
    }

    private Mono<Void> eraseTrail(final SubjectRef subject, final Set<String> heldTypes) {

        final R2dbcSubjectTrailErasure erasure = trailErasure;

        if (erasure == null || !heldTypes.isEmpty()) {

            // A held entity's trail is the evidence its retention is lawful; clearing the subject's revisions
            // wholesale would erase that alongside the rest.
            return Mono.empty();
        }
        return erasure.eraseTrail(subject).then();
    }

    private Mono<Void> destroyKey(final SubjectRef subject, final ErasureStrategy strategy) {

        final R2dbcSubjectKeyStore store = keyStore;

        if (store == null || strategy != ErasureStrategy.CRYPTO_SHRED) {

            return Mono.empty();
        }
        return store.destroy(subject).then();
    }

    private List<LegalHold> applicableHolds(final SubjectRef subject, final Instant erasedAt) {

        final LegalHoldPort port = legalHolds;

        if (port == null) {

            return List.of();
        }
        return port.holdsFor(subject).stream().filter(hold -> hold.appliesAt(erasedAt)).toList();
    }

    private static ErasureReport report(
        final SubjectRef subject, final Instant erasedAt, final List<ErasedEntity> erased,
        final List<LegalHold> holds) {

        if (holds.isEmpty()) {

            return ErasureReport.complete(subject, erasedAt, null, erased);
        }
        return ErasureReport.partial(subject, erasedAt, null, erased, holds);
    }
}
