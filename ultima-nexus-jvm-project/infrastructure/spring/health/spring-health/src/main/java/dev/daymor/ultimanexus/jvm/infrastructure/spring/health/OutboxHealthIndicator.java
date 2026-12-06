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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.health;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Actuator {@link HealthIndicator} reporting the health of the
 * framework's transactional event outbox — a backend Spring Boot has
 * no built-in check for.
 *
 * <p>
 * The indicator counts the unprocessed rows in {@code un_event_outbox}
 * (those whose {@code processed_at} is still {@code null}) and reports
 * {@code UP} with the backlog depth while the relay is keeping pace.
 * When the backlog exceeds the configured threshold — the relay has
 * stalled or the broker is unreachable — it reports {@code DOWN} so a
 * readiness probe takes the instance out of rotation until delivery
 * recovers. Per cloud-native practice this contributor belongs to the
 * <strong>readiness</strong> group, never liveness: a stalled outbox
 * should stop new traffic, not trigger a pod restart that cannot fix
 * the broker.
 * </p>
 *
 * {@snippet :
 *
 * JdbcTemplate jdbcTemplate = injectedBean;
 *
 * HealthIndicator outbox = new OutboxHealthIndicator(jdbcTemplate, 1000);
 * }
 *
 * @author Malcolm Rozé
 * @see    HealthIndicator
 * @since  0.9.0
 */
public final class OutboxHealthIndicator implements HealthIndicator {

    /** Counts the rows the relay has not yet forwarded. */
    private static final String BACKLOG_SQL = "SELECT COUNT(*) FROM un_event_outbox WHERE processed_at IS NULL";

    /** Detail key carrying the current unprocessed-row count. */
    private static final String BACKLOG_DETAIL = "backlog";

    /** Detail key carrying the configured threshold. */
    private static final String THRESHOLD_DETAIL = "threshold";

    /** The JDBC operations template used to count the backlog. */
    private final JdbcTemplate jdbcTemplate;

    /** Backlog size at or above which the outbox reports {@code DOWN}. */
    private final long threshold;

    /**
     * Creates the indicator counting the backlog through the given JDBC
     * template and degrading at the given threshold.
     *
     * @param jdbcTemplate the configured JDBC operations template.
     * @param threshold    the unprocessed-row count at or above which
     *                     the outbox is reported {@code DOWN}.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "JdbcTemplate is an injected singleton shared bean, not encapsulated state.")
    public OutboxHealthIndicator(final JdbcTemplate jdbcTemplate, final long threshold) {

        this.jdbcTemplate = jdbcTemplate;
        this.threshold = threshold;
    }

    @Override
    public Health health() {

        final Long backlog = jdbcTemplate.queryForObject(BACKLOG_SQL, Long.class);
        final long depth = depthOf(backlog);
        return statusFor(depth).withDetail(BACKLOG_DETAIL, depth).withDetail(THRESHOLD_DETAIL, threshold).build();
    }

    private static long depthOf(final @Nullable Long backlog) {

        if (backlog == null) {

            return 0L;
        }
        return backlog;
    }

    private Health.Builder statusFor(final long depth) {

        if (depth >= threshold) {

            return Health.down();
        }
        return Health.up();
    }
}
