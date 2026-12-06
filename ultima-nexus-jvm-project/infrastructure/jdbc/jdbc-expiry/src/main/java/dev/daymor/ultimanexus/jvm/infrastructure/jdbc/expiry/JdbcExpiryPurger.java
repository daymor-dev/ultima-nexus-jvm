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

package dev.daymor.ultimanexus.jvm.infrastructure.jdbc.expiry;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;

import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryResult;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.ExpiryStatements;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.PurgeStep;
import dev.daymor.ultimanexus.jvm.application.contract.schedule.PurgeTarget;

/**
 * Deletes the expired, spent or childless rows of one table in bounded, keyed batches.
 *
 * <p>
 * A run reads the clock once and applies each rule of its {@link PurgeTarget} in turn, every rule with its own cutoff
 * and its own batch budget. For a rule it repeats: select the keys of the oldest matching rows, at most
 * {@link ExpiryPolicy#batchSize()} of them, and delete exactly those keys. The delete repeats the rule's test, so a
 * row that was written again between the two statements, and no longer matches, survives, and so does a parent that
 * gained a child in the meantime. A rule ends when a batch comes back short, when nothing matching is left, or after
 * {@link ExpiryPolicy#maxBatches()} batches, whichever is first; in the last case the result says it was truncated
 * and the next run continues.
 * </p>
 *
 * <p>
 * Every statement commits on its own, so a long backlog never holds one long transaction or one long lock. Two
 * instances running at once, which the scheduling lock prevents in a cluster, still cannot delete a row twice or a
 * row that no longer matches: each delete is keyed and re-checked, and a row already gone is simply not counted.
 * </p>
 *
 * {@snippet :
 *
 * JdbcExpiryPurger purger = new JdbcExpiryPurger(jdbcClient, Clock.systemUTC(), target);
 *
 * ExpiryResult result = purger.purge(new ExpiryPolicy(Duration.ofDays(30), 1_000, 100));
 * }
 *
 * @author Malcolm Rozé
 * @see    ExpiryStatements
 * @since  0.9.0
 */
public final class JdbcExpiryPurger {

    /** The log of the purge runs. */
    private static final Logger LOG = LoggerFactory.getLogger(JdbcExpiryPurger.class);

    /** The client the statements run on. */
    private final JdbcClient client;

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
    public JdbcExpiryPurger(final JdbcClient client, final Clock clock, final PurgeTarget target) {

        this.client = Objects.requireNonNull(client, "client");
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(target, "target");
        this.name = target.name();
        this.steps = target.steps();
    }

    /**
     * Runs one purge under the given policy.
     *
     * @param  policy how long rows are kept and how much the run may delete
     * @return        what the run did, summed over the rules.
     */
    public ExpiryResult purge(final ExpiryPolicy policy) {

        Objects.requireNonNull(policy, "policy");
        final Instant now = clock.instant();
        long deleted = 0;
        int batches = 0;
        boolean truncated = false;

        for (final PurgeStep step: steps) {

            final ExpiryResult result = run(step, now, policy);

            deleted += result.deleted();
            batches += result.batches();
            truncated |= result.truncated();
        }
        final ExpiryResult total = new ExpiryResult(deleted, batches, truncated);
        report(total, policy);
        return total;
    }

    private ExpiryResult run(final PurgeStep step, final Instant now, final ExpiryPolicy policy) {

        final Object cutoff = step.cutoff(now, policy, ZoneId.systemDefault());
        long deleted = 0;
        int batches = 0;
        boolean full = true;

        while (full && batches < policy.maxBatches()) {

            final List<Object> keys = selectKeys(step, cutoff, policy.batchSize());

            if (keys.isEmpty()) {

                full = false;
            } else {

                deleted += deleteKeys(step, keys, cutoff);
                batches++;
                full = keys.size() == policy.batchSize();
            }
        }
        return new ExpiryResult(deleted, batches, full);
    }

    private List<Object> selectKeys(final PurgeStep step, final @Nullable Object cutoff, final int limit) {

        JdbcClient.StatementSpec statement = client.sql(step.select()).param(ExpiryStatements.LIMIT, limit);

        if (cutoff != null) {

            statement = statement.param(ExpiryStatements.CUTOFF, cutoff);
        }
        return statement.query((row, number) -> row.getObject(1)).list();
    }

    private int deleteKeys(final PurgeStep step, final List<Object> keys, final @Nullable Object cutoff) {

        JdbcClient.StatementSpec statement = client.sql(step.delete()).param(ExpiryStatements.IDS, keys);

        if (cutoff != null) {

            statement = statement.param(ExpiryStatements.CUTOFF, cutoff);
        }
        return statement.update();
    }

    private void report(final ExpiryResult result, final ExpiryPolicy policy) {

        if (result.truncated() && LOG.isWarnEnabled()) {

            LOG.warn("Expiry purge '{}' deleted {} rows in {} batches and stopped at its limit of {} rows per rule;"
                + " the next run continues.", name, result.deleted(), result.batches(), policy.runLimit());
        } else if (!result.truncated() && LOG.isInfoEnabled()) {

            LOG.info("Expiry purge '{}' deleted {} rows in {} batches.", name, result.deleted(), result.batches());
        }
    }
}
