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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One rule of a purge: the statement selecting the keys of the oldest matching rows and the statement deleting
 * exactly those keys that still match.
 *
 * <p>
 * Both statements use the named parameters {@value ExpiryStatements#CUTOFF}, {@value ExpiryStatements#LIMIT} and
 * {@value ExpiryStatements#IDS}. A rule whose test depends on time carries the type of the column compared, which
 * decides the form of the cutoff it binds; a rule that depends on no time ({@code revoked = true}) binds none.
 * </p>
 *
 * {@snippet :
 *
 * Object cutoff = step.cutoff(Instant.now(), policy, ZoneId.systemDefault());
 * }
 *
 * @param  kind       which retention of the policy applies to the rule
 * @param  select     the statement selecting the keys, bounded by {@code LIMIT}
 * @param  delete     the statement deleting the selected keys that still match
 * @param  cutoffType the type of the compared column, or {@code null} when the rule binds no cutoff
 * @author            Malcolm Rozé
 * @see               PurgeTarget
 * @since             0.9.0
 */
public record PurgeStep(Kind kind, String select, String delete, @Nullable ExpiryColumn cutoffType) {

    /**
     * Canonical constructor performing null-validation.
     *
     * @param kind       the kind of rule.
     * @param select     the select statement.
     * @param delete     the delete statement.
     * @param cutoffType the compared column's type, or {@code null}.
     */
    public PurgeStep {

        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(select, "select");
        Objects.requireNonNull(delete, "delete");
    }

    /**
     * Returns the cutoff this rule binds, or {@code null} when the rule depends on no time.
     *
     * @param  now    the moment the run reads
     * @param  policy the policy the run applies
     * @param  zone   the zone a local column is read in
     * @return        the cutoff in the form of the column, or {@code null}.
     */
    public @Nullable Object cutoff(final Instant now, final ExpiryPolicy policy, final ZoneId zone) {

        if (cutoffType == null) {

            return null;
        }
        return cutoffType.cutoff(now.minus(kind.keep(policy)), zone);
    }

    /** Which rule a step is, and so which retention of the policy it keeps rows for. */
    public enum Kind {

        /** Rows whose expiry moment has passed; kept for {@link ExpiryPolicy#retention()} past it. */
        EXPIRED,

        /** Rows marked spent before they expired; kept for {@link ExpiryPolicy#spentRetention()} past it. */
        SPENT,

        /** Parent rows that lost their last child; only parents older than {@link ExpiryPolicy#retention()}. */
        CHILDLESS;

        /**
         * Returns how long the policy keeps rows this rule matches.
         *
         * @param  policy the policy
         * @return        the retention of this kind of rule.
         */
        public Duration keep(final ExpiryPolicy policy) {

            if (this == SPENT) {

                return policy.spentRetention();
            }
            return policy.retention();
        }
    }
}
