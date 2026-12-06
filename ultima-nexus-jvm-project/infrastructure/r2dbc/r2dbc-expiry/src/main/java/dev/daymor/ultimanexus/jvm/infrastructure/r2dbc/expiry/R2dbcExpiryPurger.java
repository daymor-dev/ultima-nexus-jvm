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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.expiry;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryResult;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryStatements;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.PurgeStep;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.PurgeTarget;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Deletes the expired, spent or childless rows of one table in bounded, keyed batches, without holding a thread.
 *
 * <p>
 * The reactive peer of the blocking purger, with the same contract: a run fixes its time when it is subscribed to,
 * then applies each rule of its {@link PurgeTarget} in turn, every rule with its own cutoff and batch budget. A rule
 * selects the keys of the oldest matching rows, at most {@link ExpiryPolicy#batchSize()} of them, and deletes exactly
 * those keys, repeating the rule's test in the delete. It ends when a batch comes back short, when nothing matching
 * is left, or after {@link ExpiryPolicy#maxBatches()} batches. Batches run one after another, and cancelling the
 * subscription, as the scheduler does when a run times out, stops before the next one.
 * </p>
 *
 * {@snippet :
 *
 * R2dbcExpiryPurger purger = new R2dbcExpiryPurger(databaseClient, Clock.systemUTC(), target);
 *
 * Flow.Publisher<ExpiryResult> run = purger.purge(new ExpiryPolicy(Duration.ofDays(30), 1_000, 100));
 * }
 *
 * @author Malcolm Rozé
 * @see    ExpiryStatements
 * @since  0.9.0
 */
public final class R2dbcExpiryPurger {

    /** The log of the purge runs. */
    private static final Logger LOG = LoggerFactory.getLogger(R2dbcExpiryPurger.class);

    /** The client the statements run on. */
    private final DatabaseClient client;

    /** The clock the cutoff is read from. */
    private final Clock clock;

    /** The name of the purge, in the log. */
    private final String name;

    /** The rules of the purge, in the order they run. */
    private final List<PurgeStep> steps;

    /**
     * Creates a purger for one table.
     *
     * @param client the client the statements run on
     * @param clock  the clock the cutoff is read from
     * @param target the table and rules to purge
     */
    public R2dbcExpiryPurger(final DatabaseClient client, final Clock clock, final PurgeTarget target) {

        this.client = Objects.requireNonNull(client, "client");
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(target, "target");
        this.name = target.name();
        this.steps = target.steps();
    }

    /**
     * Returns one purge under the given policy, which runs when the publisher is subscribed to.
     *
     * @param  policy how long rows are kept and how much the run may delete
     * @return        a publisher of what the run did, answering exactly one value.
     */
    public Flow.Publisher<ExpiryResult> purge(final ExpiryPolicy policy) {

        return ReactorFlow.toFlow(run(policy));
    }

    /**
     * Returns one purge under the given policy as a {@link Mono}, which runs when it is subscribed to.
     *
     * @param  policy how long rows are kept and how much the run may delete
     * @return        a mono of what the run did, summed over the rules.
     */
    public Mono<ExpiryResult> run(final ExpiryPolicy policy) {

        Objects.requireNonNull(policy, "policy");
        return Mono.defer(() -> {

            final Instant now = clock.instant();

            return Flux.fromIterable(steps)
                .concatMap(step -> runStep(step, now, policy), 1)
                .collectList()
                .map(R2dbcExpiryPurger::total)
                .doOnNext(result -> report(result, policy));
        });
    }

    private Mono<ExpiryResult> runStep(final PurgeStep step, final Instant now, final ExpiryPolicy policy) {

        final Object cutoff = step.cutoff(now, policy, ZoneId.systemDefault());

        return Flux.range(1, policy.maxBatches())
            .concatMap(batch -> batch(step, cutoff, policy.batchSize()), 1)
            .takeUntil(batch -> batch.selected() < policy.batchSize())
            .collectList()
            .map(batches -> summarize(batches, policy));
    }

    private Mono<Batch> batch(final PurgeStep step, final @Nullable Object cutoff, final int limit) {

        DatabaseClient.GenericExecuteSpec statement = client.sql(step.select()).bind(ExpiryStatements.LIMIT, limit);

        if (cutoff != null) {

            statement = statement.bind(ExpiryStatements.CUTOFF, cutoff);
        }
        return statement.map((row, metadata) -> Objects.requireNonNull(row.get(0)))
            .all()
            .collectList()
            .flatMap(keys -> deleteKeys(step, keys, cutoff));
    }

    private Mono<Batch> deleteKeys(final PurgeStep step, final List<Object> keys, final @Nullable Object cutoff) {

        if (keys.isEmpty()) {

            return Mono.just(new Batch(0, 0));
        }
        DatabaseClient.GenericExecuteSpec statement = client.sql(step.delete()).bind(ExpiryStatements.IDS, keys);

        if (cutoff != null) {

            statement = statement.bind(ExpiryStatements.CUTOFF, cutoff);
        }
        return statement.fetch().rowsUpdated().map(removed -> new Batch(keys.size(), removed));
    }

    private static ExpiryResult summarize(final List<Batch> batches, final ExpiryPolicy policy) {

        long deleted = 0;
        int issued = 0;
        boolean full = false;

        for (final Batch batch: batches) {

            if (batch.selected() > 0) {

                issued++;
                deleted += batch.removed();
            }
            full = batch.selected() == policy.batchSize();
        }
        return new ExpiryResult(deleted, issued, full && issued == policy.maxBatches());
    }

    private static ExpiryResult total(final List<ExpiryResult> results) {

        long deleted = 0;
        int batches = 0;
        boolean truncated = false;

        for (final ExpiryResult result: results) {

            deleted += result.deleted();
            batches += result.batches();
            truncated |= result.truncated();
        }
        return new ExpiryResult(deleted, batches, truncated);
    }

    private void report(final ExpiryResult result, final ExpiryPolicy policy) {

        if (result.truncated() && LOG.isWarnEnabled()) {

            LOG.warn("Expiry purge '{}' deleted {} rows in {} batches and stopped at its limit of {} rows per rule;"
                + " the next run continues.", name, result.deleted(), result.batches(), policy.runLimit());
        } else if (!result.truncated() && LOG.isInfoEnabled()) {

            LOG.info("Expiry purge '{}' deleted {} rows in {} batches.", name, result.deleted(), result.batches());
        }
    }

    /**
     * What one batch selected and removed.
     *
     * @param selected how many keys the batch selected
     * @param removed  how many rows the delete removed
     */
    private record Batch(int selected, long removed) {}
}
