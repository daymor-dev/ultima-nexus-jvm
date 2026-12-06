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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.BulkStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkReturnRepresentation;

/**
 * The per-request directives a bulk or filtered-write controller
 * parsed from the {@code Prefer:} header and the query string,
 * resolved into a single immutable value.
 *
 * <p>
 * Every field defers to the application or per-entity default when
 * the request did not express a preference:
 * </p>
 * <ul>
 * <li>{@code dryRun} — {@code true} for {@code ?dryRun=true} or
 * {@code Prefer: tx=rollback} (run, report the affected-row count,
 * roll back); {@code false} otherwise.</li>
 * <li>{@code strategyOverride} — the {@link BulkStrategy} the
 * request asked for via {@code Prefer: tx=…}, or {@code null} to
 * use the configured default. {@code tx=rollback} sets
 * {@code dryRun} rather than a strategy.</li>
 * <li>{@code strictHandling} — {@code Boolean.TRUE} for
 * {@code Prefer: handling=strict}, {@code Boolean.FALSE} for
 * {@code handling=lenient}, {@code null} to use the application
 * default.</li>
 * <li>{@code returnRepresentation} — the body shape from
 * {@code Prefer: return=…}; {@link BulkReturnRepresentation#FULL}
 * when absent.</li>
 * <li>{@code limits} — the {@link BulkLimitPreferences} carrying
 * {@code Prefer: max-affected=N}, {@code ?limit=N}, and
 * {@code ?order=column}.</li>
 * <li>{@code confirmEmpty} — {@code true} for
 * {@code ?confirmEmpty=true}, the escape hatch that authorises an
 * unfiltered (whole-collection) write under {@code ENFORCE}.</li>
 * <li>{@code missingAsDefault} — {@code true} for {@code Prefer:
 * missing=default} (on a filtered {@code PUT}, columns absent from
 * the replacement template take their database {@code DEFAULT}
 * rather than {@code NULL}).</li>
 * </ul>
 *
 * {@snippet :
 *
 * BulkPreferences prefs = BulkPreferences.builder().dryRun(true).strictHandling(Boolean.TRUE).build();
 *
 * if (prefs.dryRun()) {
 *
 *     // execute then roll back, returning the affected-row count
 * }
 * }
 *
 * @param  dryRun               whether to execute then roll back.
 * @param  strategyOverride     the requested transaction strategy,
 *                              or {@code null}.
 * @param  strictHandling       {@code Boolean.TRUE} for strict
 *                              validation handling,
 *                              {@code Boolean.FALSE} for lenient,
 *                              {@code null} for the application
 *                              default.
 * @param  returnRepresentation the requested body shape; never
 *                              {@code null}.
 * @param  limits               the bound-related directives; never
 *                              {@code null}.
 * @param  confirmEmpty         whether the request authorises an
 *                              unfiltered write.
 * @param  missingAsDefault     whether absent columns on a filtered
 *                              {@code PUT} take their database
 *                              default.
 * @author                      Malcolm Rozé
 * @see                         BulkPreferHeaderParser
 * @since                       0.9.0
 */
public record BulkPreferences(
    boolean dryRun, @Nullable BulkStrategy strategyOverride, @Nullable Boolean strictHandling,
    BulkReturnRepresentation returnRepresentation, BulkLimitPreferences limits, boolean confirmEmpty,
    boolean missingAsDefault) {

    /**
     * Canonical constructor defaulting {@code returnRepresentation}
     * to {@link BulkReturnRepresentation#FULL} and {@code limits}
     * to {@link BulkLimitPreferences#none()} when {@code null}.
     */
    public BulkPreferences {

        if (returnRepresentation == null) {

            returnRepresentation = BulkReturnRepresentation.FULL;
        }

        if (limits == null) {

            limits = BulkLimitPreferences.none();
        }
    }

    /**
     * Returns the "no preferences expressed" value — no dry-run,
     * no strategy override, full representation, application
     * defaults everywhere.
     *
     * @return an empty {@code BulkPreferences}.
     */
    public static BulkPreferences none() {

        return new BulkPreferences(false, null, null, BulkReturnRepresentation.FULL, BulkLimitPreferences.none(), false,
            false);
    }

    /**
     * Convenience accessor for the {@code ?limit=N} bound.
     *
     * @return the limit, or {@code null}.
     */
    @Nullable
    public Integer limit() {

        return limits.limit();
    }

    /**
     * Convenience accessor for the {@code ?order=column} ordering
     * column.
     *
     * @return the column, or {@code null}.
     */
    @Nullable
    public String order() {

        return limits.order();
    }

    /**
     * Convenience accessor for the {@code Prefer: max-affected=N}
     * downward cap.
     *
     * @return the per-request cap, or {@code null}.
     */
    @Nullable
    public Integer maxAffectedOverride() {

        return limits.maxAffectedOverride();
    }

    /**
     * Returns a mutable builder for assembling a
     * {@code BulkPreferences}, pre-populated with the
     * {@link #none()} defaults.
     *
     * @return a new builder.
     */
    public static Builder builder() {

        return new Builder();
    }

    /**
     * Mutable assembler for {@link BulkPreferences}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static final class Builder {

        /** Whether to execute then roll back. */
        private boolean dryRunValue;

        /** The requested transaction strategy, or {@code null}. */
        @Nullable
        private BulkStrategy strategyOverrideValue;

        /** Strict ({@code TRUE}) / lenient ({@code FALSE}) / default ({@code null}) validation handling. */
        @Nullable
        private Boolean strictHandlingValue;

        /** The requested body shape. */
        private BulkReturnRepresentation returnRepresentationValue = BulkReturnRepresentation.FULL;

        /** A downward-only per-request affected-row cap, or {@code null}. */
        @Nullable
        private Integer maxAffectedOverrideValue;

        /** The {@code ?limit=N} bound, or {@code null}. */
        @Nullable
        private Integer limitValue;

        /** The {@code ?order=column} ordering column, or {@code null}. */
        @Nullable
        private String orderValue;

        /** Whether the request authorises an unfiltered write. */
        private boolean confirmEmptyValue;

        /** Whether absent columns on a filtered {@code PUT} take their database default. */
        private boolean missingAsDefaultValue;

        private Builder() {

            // Pre-populated with the none() defaults
        }

        /**
         * Sets the dry-run flag.
         *
         * @param  value whether to execute then roll back.
         * @return       this builder.
         */
        public Builder dryRun(final boolean value) {

            this.dryRunValue = value;
            return this;
        }

        /**
         * Sets the requested transaction strategy.
         *
         * @param  value the strategy, or {@code null}.
         * @return       this builder.
         */
        public Builder strategyOverride(@Nullable final BulkStrategy value) {

            this.strategyOverrideValue = value;
            return this;
        }

        /**
         * Sets the validation-handling flag.
         *
         * @param  value strict ({@code TRUE}) / lenient
         *               ({@code FALSE}) / default ({@code null}).
         * @return       this builder.
         */
        public Builder strictHandling(@Nullable final Boolean value) {

            this.strictHandlingValue = value;
            return this;
        }

        /**
         * Sets the requested body shape.
         *
         * @param  value the representation; never {@code null}.
         * @return       this builder.
         */
        public Builder returnRepresentation(final BulkReturnRepresentation value) {

            this.returnRepresentationValue = value;
            return this;
        }

        /**
         * Sets the downward-only per-request affected-row cap.
         *
         * @param  value the cap, or {@code null}.
         * @return       this builder.
         */
        public Builder maxAffectedOverride(@Nullable final Integer value) {

            this.maxAffectedOverrideValue = value;
            return this;
        }

        /**
         * Sets the {@code ?limit=N} bound.
         *
         * @param  value the bound, or {@code null}.
         * @return       this builder.
         */
        public Builder limit(@Nullable final Integer value) {

            this.limitValue = value;
            return this;
        }

        /**
         * Sets the {@code ?order=column} ordering column.
         *
         * @param  value the column, or {@code null}.
         * @return       this builder.
         */
        public Builder order(@Nullable final String value) {

            this.orderValue = value;
            return this;
        }

        /**
         * Sets the {@code confirmEmpty} flag.
         *
         * @param  value whether the request authorises an
         *               unfiltered write.
         * @return       this builder.
         */
        public Builder confirmEmpty(final boolean value) {

            this.confirmEmptyValue = value;
            return this;
        }

        /**
         * Sets the {@code missing=default} flag.
         *
         * @param  value whether absent columns on a filtered
         *               {@code PUT} take their database default.
         * @return       this builder.
         */
        public Builder missingAsDefault(final boolean value) {

            this.missingAsDefaultValue = value;
            return this;
        }

        /**
         * Builds the immutable {@link BulkPreferences}.
         *
         * @return the assembled value.
         */
        public BulkPreferences build() {

            return new BulkPreferences(dryRunValue, strategyOverrideValue, strictHandlingValue,
                returnRepresentationValue, new BulkLimitPreferences(maxAffectedOverrideValue, limitValue, orderValue),
                confirmEmptyValue, missingAsDefaultValue);
        }
    }
}
