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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Deletes the rows of an entity once they have expired, as a scheduled, bounded batch delete.
 *
 * <p>
 * Place {@code @Expires} on a persisted entity next to {@code @GenerateStack} and name the temporal
 * {@link #field() field} that says when a row stops being needed. The framework generates a registrar that
 * schedules a purge of that table: each run deletes the rows whose field is older than {@link #after()}, oldest
 * first, in batches of {@link #batchSize()}, and stops after {@link #maxBatches()} batches. A table that has fallen
 * far behind is therefore worked off over several runs instead of in one statement that locks it. The purge runs
 * through the scheduling port, so it is claimed by one instance of a cluster when a lock backend is configured, it
 * does not overlap a run still going, and it can be started on demand by name.
 * </p>
 *
 * <p>
 * The field is either the moment a row expires ({@code after} left at zero: a token valid until
 * {@code expiresAt}) or the moment it was written, with {@code after} the retention ({@code after = "P30D"} on a
 * {@code createdAt}). It must be an {@code Instant}, {@code OffsetDateTime}, {@code LocalDateTime} or
 * {@code LocalDate}, and it must carry {@link Indexed}: a purge that scanned the table on every run would be the
 * very load it exists to relieve, so a missing index is reported as a build error.
 * </p>
 *
 * <p>
 * Rows that are finished with before they expire are named by {@link #spent()}: a {@code boolean} component such as
 * {@code revoked} (a row is spent when it is true), or a nullable temporal component such as {@code consumedAt} (a
 * row is spent once it is set, and is kept for {@link #spentAfter()} past that moment). The purge then also deletes
 * the spent rows, as a second rule with its own bounded batches, without waiting for the expiry. A refresh token
 * rotated or revoked long before it expires, or a one-time code already used, therefore stops filling the table.
 * Like {@link #field()}, the spent component must carry {@link Indexed}. A parent whose children are gone is
 * declared on the parent with {@link PurgeChildless}.
 * </p>
 *
 * <p>
 * The purge deletes rows directly in the table, once per table and across tenants: it runs as the system, not as a
 * user, so row ownership and tenant filters do not narrow it, and it raises no domain events and writes no history.
 * Children are removed by the database's own foreign-key cascade or the delete fails and is recorded as a failed
 * run. The entity must persist to a relational store and have a single-column key.
 * </p>
 *
 * <p>
 * The annotation names the purge and fixes its defaults; the operator retunes it per environment under
 * {@code ultima-nexus.schedule.tasks.<name>.*}: {@code cron} (or a rate or delay), {@code retention},
 * {@code batch-size}, {@code max-batches}, and {@code enabled=false} to switch it off. A configured value always
 * wins over the declared one.
 * </p>
 *
 * {@snippet :
 *
 * @GenerateStack
 * @Expires(field = "attemptedAt", after = "P30D", name = "login-attempts-purge")
 * public record LoginAttempt(@Nullable UUID id, String address, @Indexed Instant attemptedAt) {}
 *
 * @GenerateStack
 * @Expires(field = "expiresAt", after = "P7D", spent = "revoked", name = "refresh-token-purge")
 * public record RefreshToken(@Nullable UUID id, @Indexed Instant expiresAt, @Indexed boolean revoked) {}
 * }
 *
 * @author Malcolm Rozé
 * @see    PurgeChildless
 * @see    Schedule
 * @see    Indexed
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Expires {

    /** The duration that waits for nothing: rows are deleted as soon as they qualify. */
    String NO_WAIT = "PT0S";

    /**
     * The record component holding the moment compared against the retention.
     *
     * @return the name of a temporal component carrying {@link Indexed}.
     */
    String field();

    /**
     * How long past {@link #field()} a row is kept, as an ISO-8601 duration such as {@code PT0S}, {@code PT12H} or
     * {@code P30D}. Zero deletes a row once its field has passed.
     *
     * @return the retention.
     */
    String after() default NO_WAIT;

    /**
     * The record component marking a row spent before it expires: a {@code boolean} (spent when true) or a nullable
     * temporal component (spent once set). Empty declares no early deletion. The component must carry
     * {@link Indexed}.
     *
     * @return the name of a boolean or temporal component, or empty.
     */
    String spent() default "";

    /**
     * How long a row marked spent by a temporal {@link #spent()} component is kept past that moment, as an ISO-8601
     * duration. Zero deletes it at once. A row marked spent by a {@code boolean} has no moment to count from, so a
     * duration other than zero is refused for it.
     *
     * @return the spent retention.
     */
    String spentAfter() default NO_WAIT;

    /**
     * The logical schedule name the purge is registered under and retuned by. Empty derives
     * {@code <entity-in-kebab-case>-expiry}.
     *
     * @return the schedule name.
     */
    String name() default "";

    /**
     * The cron expression the purge fires on, in Spring's six-field form. The default is the top of every hour.
     *
     * @return the cron expression.
     */
    String cron() default "0 0 * * * *";

    /**
     * The time zone the {@link #cron()} expression is evaluated in. Empty uses the server's zone.
     *
     * @return the time-zone id.
     */
    String zone() default "";

    /**
     * The most rows one delete statement removes, between 1 and 10000.
     *
     * @return the batch size.
     */
    int batchSize() default 1_000;

    /**
     * The most delete statements one run issues, between 1 and 10000. A run therefore deletes at most
     * {@code batchSize * maxBatches} rows.
     *
     * @return the batch count.
     */
    int maxBatches() default 100;
}
