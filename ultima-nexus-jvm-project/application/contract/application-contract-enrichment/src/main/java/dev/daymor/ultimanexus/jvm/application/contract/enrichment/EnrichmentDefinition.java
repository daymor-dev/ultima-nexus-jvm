/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.enrichment;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The immutable declaration of one enrichment: its identity, the fields the model may see and the limits.
 *
 * <p>
 * Every limit has a default and a ceiling; a value above its ceiling is refused when the definition is created, never
 * clamped. The field list has no default: what leaves the system is always a deliberate choice, and it governs the
 * reference rows of {@link EnrichmentSource#contextRows(Object)} exactly as it governs the rows being enriched.
 * </p>
 *
 * <p>
 * A source whose rows each belong to a tenant is declared tenant-scoped: it is swept and enqueued only under a bound
 * tenant, so each batch holds one tenant's rows and runs under that tenant, and the scheduled sweep runs once per
 * tenant.
 * </p>
 *
 * {@snippet :
 *
 * EnrichmentDefinition definition = EnrichmentDefinition.of("track-tags", 3)
 *     .withFields("title", "artist")
 *     .withBatchSize(25)
 *     .withMaxBatchesPerRun(4)
 *     .withMaxContextRows(200);
 * }
 *
 * @param  name          the stable identity, {@code [A-Za-z0-9._-]{1,64}}.
 * @param  promptVersion the prompt version, part of every batch's idempotency key.
 * @param  fields        the only field names the model may see.
 * @param  model         the model id or alias, empty for the default.
 * @param  limits        the bounds of a sweep and of a prompt.
 * @param  tenantScoped  whether every row belongs to a tenant, so the source is enriched one tenant at a time.
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record EnrichmentDefinition(
    String name, int promptVersion, List<String> fields, String model, Limits limits, boolean tenantScoped) {

    /** The rows per prompt when the source says nothing. */
    public static final int DEFAULT_BATCH_SIZE = 20;

    /** The most rows per prompt. */
    public static final int MAX_BATCH_SIZE = 100;

    /** The batches per sweep when the source says nothing. */
    public static final int DEFAULT_BATCHES_PER_RUN = 5;

    /** The most batches per sweep. */
    public static final int MAX_BATCHES_PER_RUN = 50;

    /** The characters of one field value that are sent when the source says nothing. */
    public static final int DEFAULT_FIELD_CHARS = 500;

    /** The most characters of one field value that may be sent. */
    public static final int MAX_FIELD_CHARS = 4000;

    /** The reference rows per prompt when the source says nothing. */
    public static final int DEFAULT_CONTEXT_ROWS = 50;

    /** The most reference rows per prompt. */
    public static final int MAX_CONTEXT_ROWS = 500;

    /** The characters of the whole reference block when the source says nothing. */
    public static final int DEFAULT_CONTEXT_CHARS = 20_000;

    /** The most characters the reference block may hold. */
    public static final int MAX_CONTEXT_CHARS = 200_000;

    /** The longest source name. */
    public static final int MAX_NAME_LENGTH = 64;

    /** The lowest prompt version and limit. */
    private static final int MINIMUM = 1;

    /** The names a source may have. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._-]{1," + MAX_NAME_LENGTH + "}");

    /** The field name the data block reserves for the row identifier. */
    private static final String RESERVED = "id";

    /** The names a field may have. */
    private static final Pattern FIELD = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,63}");

    /**
     * Validates the declaration.
     *
     * @param name          the source name.
     * @param promptVersion the prompt version, positive.
     * @param fields        the allowed field names; may be empty only on a definition not yet complete.
     * @param model         the model, empty for the default.
     * @param limits        the bounds of a sweep and of a prompt.
     * @param tenantScoped  whether every row belongs to a tenant.
     */
    public EnrichmentDefinition {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(model, "model");
        Objects.requireNonNull(limits, "limits");

        if (!NAME.matcher(name).matches()) {

            throw new IllegalArgumentException("name must match [A-Za-z0-9._-]{1," + MAX_NAME_LENGTH + "}");
        }

        if (promptVersion < MINIMUM) {

            throw new IllegalArgumentException("promptVersion must be at least 1");
        }

        fields = List.copyOf(new LinkedHashSet<>(fields));

        for (final String field: fields) {

            if (!FIELD.matcher(field).matches() || RESERVED.equals(field)) {

                throw new IllegalArgumentException(
                    "a field name must match [A-Za-z][A-Za-z0-9_]{0,63} and must not be 'id'");
            }
        }
    }

    /**
     * Starts a definition with the default limits and no field: add the fields before use.
     *
     * {@snippet :
     *
     * EnrichmentDefinition definition = EnrichmentDefinition.of("track-tags", 1).withFields("title");
     * }
     *
     * @param  name          the source name.
     * @param  promptVersion the prompt version, at least 1.
     * @return               the definition.
     */
    public static EnrichmentDefinition of(final String name, final int promptVersion) {

        return new EnrichmentDefinition(name, promptVersion, List.of(), "", Limits.defaults(), false);
    }

    /**
     * Returns the rows per prompt.
     *
     * {@snippet :
     *
     * int rows = definition.batchSize();
     * }
     *
     * @return the rows per prompt.
     */
    public int batchSize() {

        return limits.batchSize();
    }

    /**
     * Returns the batches one sweep may queue.
     *
     * {@snippet :
     *
     * int batches = definition.maxBatchesPerRun();
     * }
     *
     * @return the batches per sweep.
     */
    public int maxBatchesPerRun() {

        return limits.maxBatchesPerRun();
    }

    /**
     * Returns the characters of one field value that are sent.
     *
     * {@snippet :
     *
     * int chars = definition.maxFieldChars();
     * }
     *
     * @return the characters per field value.
     */
    public int maxFieldChars() {

        return limits.maxFieldChars();
    }

    /**
     * Returns the reference rows one prompt may carry.
     *
     * {@snippet :
     *
     * int rows = definition.maxContextRows();
     * }
     *
     * @return the reference rows per prompt.
     */
    public int maxContextRows() {

        return limits.maxContextRows();
    }

    /**
     * Returns the characters the reference block of one prompt may hold.
     *
     * {@snippet :
     *
     * int chars = definition.maxContextChars();
     * }
     *
     * @return the characters of the reference block.
     */
    public int maxContextChars() {

        return limits.maxContextChars();
    }

    /**
     * Names the fields the model may see.
     *
     * {@snippet :
     *
     * EnrichmentDefinition definition = EnrichmentDefinition.of("n", 1).withFields("title", "artist");
     * }
     *
     * @param  allowed the field names; nothing else is ever sent.
     * @return         the definition.
     */
    public EnrichmentDefinition withFields(final String... allowed) {

        return new EnrichmentDefinition(name, promptVersion, List.of(allowed), model, limits, tenantScoped);
    }

    /**
     * Names the model.
     *
     * {@snippet :
     *
     * EnrichmentDefinition definition = EnrichmentDefinition.of("n", 1).withModel("fast");
     * }
     *
     * @param  id the model id or alias.
     * @return    the definition.
     */
    public EnrichmentDefinition withModel(final String id) {

        return new EnrichmentDefinition(name, promptVersion, fields, id, limits, tenantScoped);
    }

    /**
     * Sets the rows per prompt.
     *
     * {@snippet :
     *
     * EnrichmentDefinition definition = EnrichmentDefinition.of("n", 1).withBatchSize(10);
     * }
     *
     * @param  rows the rows per prompt, at most {@link #MAX_BATCH_SIZE}.
     * @return      the definition.
     */
    public EnrichmentDefinition withBatchSize(final int rows) {

        return new EnrichmentDefinition(name, promptVersion, fields, model, limits.withBatchSize(rows), tenantScoped);
    }

    /**
     * Sets the batches one sweep may queue.
     *
     * {@snippet :
     *
     * EnrichmentDefinition definition = EnrichmentDefinition.of("n", 1).withMaxBatchesPerRun(2);
     * }
     *
     * @param  batches the batches, at most {@link #MAX_BATCHES_PER_RUN}.
     * @return         the definition.
     */
    public EnrichmentDefinition withMaxBatchesPerRun(final int batches) {

        return new EnrichmentDefinition(name, promptVersion, fields, model, limits.withMaxBatchesPerRun(batches),
            tenantScoped);
    }

    /**
     * Sets the characters of one field value that are sent.
     *
     * {@snippet :
     *
     * EnrichmentDefinition definition = EnrichmentDefinition.of("n", 1).withMaxFieldChars(200);
     * }
     *
     * @param  chars the characters, at most {@link #MAX_FIELD_CHARS}.
     * @return       the definition.
     */
    public EnrichmentDefinition withMaxFieldChars(final int chars) {

        return new EnrichmentDefinition(name, promptVersion, fields, model, limits.withMaxFieldChars(chars),
            tenantScoped);
    }

    /**
     * Sets the reference rows one prompt may carry; the rest are left out.
     *
     * {@snippet :
     *
     * EnrichmentDefinition definition = EnrichmentDefinition.of("n", 1).withMaxContextRows(200);
     * }
     *
     * @param  rows the reference rows, at most {@link #MAX_CONTEXT_ROWS}.
     * @return      the definition.
     */
    public EnrichmentDefinition withMaxContextRows(final int rows) {

        return new EnrichmentDefinition(name, promptVersion, fields, model, limits.withMaxContextRows(rows),
            tenantScoped);
    }

    /**
     * Sets the characters the reference block of one prompt may hold; rows that would not fit are left out.
     *
     * {@snippet :
     *
     * EnrichmentDefinition definition = EnrichmentDefinition.of("n", 1).withMaxContextChars(10_000);
     * }
     *
     * @param  chars the characters, at most {@link #MAX_CONTEXT_CHARS}.
     * @return       the definition.
     */
    public EnrichmentDefinition withMaxContextChars(final int chars) {

        return new EnrichmentDefinition(name, promptVersion, fields, model, limits.withMaxContextChars(chars),
            tenantScoped);
    }

    /**
     * Declares that every row belongs to a tenant: the source is swept and enqueued one tenant at a time, under the
     * bound tenant only.
     *
     * {@snippet :
     *
     * EnrichmentDefinition definition = EnrichmentDefinition.of("note-tags", 1).withFields("body").withTenantScope();
     * }
     *
     * @return the definition.
     */
    public EnrichmentDefinition withTenantScope() {

        return new EnrichmentDefinition(name, promptVersion, fields, model, limits, true);
    }

    /**
     * The bounds of a sweep and of a prompt.
     *
     * {@snippet :
     *
     * EnrichmentDefinition.Limits limits = EnrichmentDefinition.Limits.defaults().withBatchSize(10);
     * }
     *
     * @param batchSize        the rows per prompt.
     * @param maxBatchesPerRun the batches one sweep may queue.
     * @param maxFieldChars    the characters of one field value that are sent.
     * @param maxContextRows   the reference rows one prompt may carry.
     * @param maxContextChars  the characters the reference block of one prompt may hold.
     */
    public record Limits(
        int batchSize, int maxBatchesPerRun, int maxFieldChars, int maxContextRows, int maxContextChars) {

        /**
         * Refuses a value outside its range.
         *
         * @param batchSize        the rows per prompt.
         * @param maxBatchesPerRun the batches per sweep.
         * @param maxFieldChars    the characters per field value.
         * @param maxContextRows   the reference rows per prompt.
         * @param maxContextChars  the characters of the reference block.
         */
        public Limits {

            requireBetween(batchSize, MAX_BATCH_SIZE, "batchSize");
            requireBetween(maxBatchesPerRun, MAX_BATCHES_PER_RUN, "maxBatchesPerRun");
            requireBetween(maxFieldChars, MAX_FIELD_CHARS, "maxFieldChars");
            requireBetween(maxContextRows, MAX_CONTEXT_ROWS, "maxContextRows");
            requireBetween(maxContextChars, MAX_CONTEXT_CHARS, "maxContextChars");
        }

        /**
         * The default limits.
         *
         * {@snippet :
         *
         * EnrichmentDefinition.Limits limits = EnrichmentDefinition.Limits.defaults();
         * }
         *
         * @return the limits.
         */
        public static Limits defaults() {

            return new Limits(DEFAULT_BATCH_SIZE, DEFAULT_BATCHES_PER_RUN, DEFAULT_FIELD_CHARS, DEFAULT_CONTEXT_ROWS,
                DEFAULT_CONTEXT_CHARS);
        }

        /**
         * Changes the rows per prompt.
         *
         * {@snippet :
         *
         * EnrichmentDefinition.Limits limits = EnrichmentDefinition.Limits.defaults().withBatchSize(10);
         * }
         *
         * @param  rows the rows per prompt.
         * @return      the limits.
         */
        public Limits withBatchSize(final int rows) {

            return new Limits(rows, maxBatchesPerRun, maxFieldChars, maxContextRows, maxContextChars);
        }

        /**
         * Changes the batches per sweep.
         *
         * {@snippet :
         *
         * EnrichmentDefinition.Limits limits = EnrichmentDefinition.Limits.defaults().withMaxBatchesPerRun(2);
         * }
         *
         * @param  batches the batches per sweep.
         * @return         the limits.
         */
        public Limits withMaxBatchesPerRun(final int batches) {

            return new Limits(batchSize, batches, maxFieldChars, maxContextRows, maxContextChars);
        }

        /**
         * Changes the characters per field value.
         *
         * {@snippet :
         *
         * EnrichmentDefinition.Limits limits = EnrichmentDefinition.Limits.defaults().withMaxFieldChars(200);
         * }
         *
         * @param  chars the characters per field value.
         * @return       the limits.
         */
        public Limits withMaxFieldChars(final int chars) {

            return new Limits(batchSize, maxBatchesPerRun, chars, maxContextRows, maxContextChars);
        }

        /**
         * Changes the reference rows per prompt.
         *
         * {@snippet :
         *
         * EnrichmentDefinition.Limits limits = EnrichmentDefinition.Limits.defaults().withMaxContextRows(200);
         * }
         *
         * @param  rows the reference rows per prompt.
         * @return      the limits.
         */
        public Limits withMaxContextRows(final int rows) {

            return new Limits(batchSize, maxBatchesPerRun, maxFieldChars, rows, maxContextChars);
        }

        /**
         * Changes the characters of the reference block.
         *
         * {@snippet :
         *
         * EnrichmentDefinition.Limits limits = EnrichmentDefinition.Limits.defaults().withMaxContextChars(10_000);
         * }
         *
         * @param  chars the characters of the reference block.
         * @return       the limits.
         */
        public Limits withMaxContextChars(final int chars) {

            return new Limits(batchSize, maxBatchesPerRun, maxFieldChars, maxContextRows, chars);
        }

        private static void requireBetween(final int value, final int ceiling, final String label) {

            if (value < MINIMUM || value > ceiling) {

                throw new IllegalArgumentException(label + " must be between 1 and " + ceiling);
            }
        }
    }
}
