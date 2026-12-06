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

package dev.daymor.ultimanexus.jvm.processor.common.expiry;

import java.time.Duration;
import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * The neutral reading of one {@code @Expires} declaration.
 *
 * <p>
 * Carries what the generator needs to emit the purge registration — the schedule name, the table and columns as
 * they are spelled in the migration, the declared limits and the cadence — with no scheduler or database type
 * anywhere.
 * </p>
 *
 * {@snippet :
 *
 * ExpiryConfig config
 *     = ExpiryConfigReader.read(source, "LoginAttempt", "login_attempt", plan, environment).orElseThrow();
 * }
 *
 * @param  name    the logical schedule name; never empty
 * @param  target  the table and columns the purge works on
 * @param  limits  how long rows are kept and how much one run may delete
 * @param  cadence when the purge fires
 * @author         Malcolm Rozé
 * @see            ExpiryConfigReader
 * @since          0.9.0
 */
public record ExpiryConfig(String name, Target target, Limits limits, Cadence cadence) {

    /** The name of the column-type argument, in the null checks. */
    private static final String COLUMN_TYPE = "columnType";

    /**
     * Canonical constructor performing null-validation.
     *
     * @param name    the logical schedule name.
     * @param target  the table and columns.
     * @param limits  the retention and bounds.
     * @param cadence when the purge fires.
     */
    public ExpiryConfig {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(limits, "limits");
        Objects.requireNonNull(cadence, "cadence");
    }

    /**
     * The table and columns a purge works on, as the migration spells them.
     *
     * @param  table        the table, schema qualified when the entity names a schema
     * @param  idColumn     the primary-key column
     * @param  expiryColumn the column holding the expiry moment
     * @param  columnType   the name of the {@code ExpiryColumn} constant matching the field's type
     * @param  spent        the column marking a row spent before it expires, or {@code null}
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record Target(String table, String idColumn, String expiryColumn, String columnType, @Nullable Spent spent) {

        /**
         * Canonical constructor performing null-validation.
         *
         * @param table        the table.
         * @param idColumn     the primary-key column.
         * @param expiryColumn the expiry column.
         * @param columnType   the expiry column type constant.
         * @param spent        the spent column, or {@code null}.
         */
        public Target {

            Objects.requireNonNull(table, "table");
            Objects.requireNonNull(idColumn, "idColumn");
            Objects.requireNonNull(expiryColumn, "expiryColumn");
            Objects.requireNonNull(columnType, COLUMN_TYPE);
        }

        /**
         * Creates the target of a purge that deletes expired rows only.
         *
         * @param table        the table.
         * @param idColumn     the primary-key column.
         * @param expiryColumn the expiry column.
         * @param columnType   the expiry column type constant.
         */
        public Target(final String table, final String idColumn, final String expiryColumn, final String columnType) {

            this(table, idColumn, expiryColumn, columnType, null);
        }
    }

    /**
     * The column that marks a row spent before it expires.
     *
     * @param  column     the column as the migration spells it
     * @param  columnType the name of the {@code ExpiryColumn} constant for a temporal column, or empty for a flag
     * @author            Malcolm Rozé
     * @since             0.9.0
     */
    public record Spent(String column, String columnType) {

        /**
         * Canonical constructor performing null-validation.
         *
         * @param column     the column.
         * @param columnType the temporal type constant, or empty for a flag.
         */
        public Spent {

            Objects.requireNonNull(column, "column");
            Objects.requireNonNull(columnType, COLUMN_TYPE);
        }

        /**
         * Returns whether the column is a boolean flag rather than a moment.
         *
         * @return {@code true} for a flag.
         */
        public boolean isFlag() {

            return columnType.isEmpty();
        }
    }

    /**
     * How long rows are kept and how much one run may delete.
     *
     * @param  retention      how long past the field a row is kept
     * @param  batchSize      the most rows one delete statement removes
     * @param  maxBatches     the most delete statements one run issues
     * @param  spentRetention how long a row marked spent by a moment is kept past it
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    public record Limits(Duration retention, int batchSize, int maxBatches, Duration spentRetention) {

        /**
         * Canonical constructor performing null-validation.
         *
         * @param retention      the retention.
         * @param batchSize      the batch size.
         * @param maxBatches     the batch count.
         * @param spentRetention the spent retention.
         */
        public Limits {

            Objects.requireNonNull(retention, "retention");
            Objects.requireNonNull(spentRetention, "spentRetention");
        }

        /**
         * Creates limits that delete rows marked spent at once.
         *
         * @param retention  the retention.
         * @param batchSize  the batch size.
         * @param maxBatches the batch count.
         */
        public Limits(final Duration retention, final int batchSize, final int maxBatches) {

            this(retention, batchSize, maxBatches, Duration.ZERO);
        }
    }

    /**
     * When the purge fires.
     *
     * @param  cron the cron expression
     * @param  zone the time-zone id the cron is evaluated in, or empty for the server's zone
     * @author      Malcolm Rozé
     * @since       0.9.0
     */
    public record Cadence(String cron, String zone) {

        /**
         * Canonical constructor performing null-validation.
         *
         * @param cron the cron expression.
         * @param zone the time-zone id.
         */
        public Cadence {

            Objects.requireNonNull(cron, "cron");
            Objects.requireNonNull(zone, "zone");
        }
    }
}
