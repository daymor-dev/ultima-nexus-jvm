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

package dev.daymor.ultimanexus.jvm.application.contract.embedding;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * The immutable declaration of one embedded collection: its identity, the version of its text and the limits.
 *
 * <p>
 * Every limit has a default and a ceiling; a value outside its range is refused when the definition is created, never
 * clamped. The ceilings keep one embedding request at most {@value #MAX_BATCH_SIZE} texts of at most
 * {@value #MAX_TEXT_CHARS} characters, well inside the per-request limits of the common embedding providers.
 * </p>
 *
 * <p>
 * A collection whose rows each belong to a tenant is declared tenant-scoped: it is swept and indexed only under a
 * bound tenant, one tenant at a time, every vector records the tenant it was made under, and a sweep compares and
 * removes only that tenant's vectors, so one tenant's rows never decide what happens to another's.
 * </p>
 *
 * {@snippet :
 *
 * EmbeddingDefinition definition
 *     = EmbeddingDefinition.of("tracks", 2).withBatchSize(50).withMaxBatchesPerRun(4).withMaxTextChars(1000);
 * }
 *
 * @param  name             the stable identity, {@code [A-Za-z0-9._-]{1,64}}: the collection key stored beside every
 *                          vector, the schedule name and the run-now path.
 * @param  textVersion      the version of how the text is built; bump it and every row is embedded again.
 * @param  batchSize        the texts per embedding request.
 * @param  maxBatchesPerRun the batches one sweep may queue.
 * @param  maxTextChars     the characters of a text that are embedded; the rest is cut.
 * @param  pageSize         the rows one page of a scan reads.
 * @param  tenantScoped     whether every row belongs to a tenant, so the collection is indexed one tenant at a time.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record EmbeddingDefinition(
    String name, int textVersion, int batchSize, int maxBatchesPerRun, int maxTextChars, int pageSize,
    boolean tenantScoped) {

    /** The texts per request when the source says nothing. */
    public static final int DEFAULT_BATCH_SIZE = 50;

    /** The most texts per request. */
    public static final int MAX_BATCH_SIZE = 100;

    /** The batches per sweep when the source says nothing. */
    public static final int DEFAULT_BATCHES_PER_RUN = 5;

    /** The most batches per sweep. */
    public static final int MAX_BATCHES_PER_RUN = 50;

    /** The characters of a text that are embedded when the source says nothing. */
    public static final int DEFAULT_TEXT_CHARS = 2000;

    /** The most characters of a text that may be embedded. */
    public static final int MAX_TEXT_CHARS = 8000;

    /** The rows per scan page when the source says nothing. */
    public static final int DEFAULT_PAGE_SIZE = 500;

    /** The most rows per scan page. */
    public static final int MAX_PAGE_SIZE = 1000;

    /** The longest name. */
    public static final int MAX_NAME_LENGTH = 64;

    /** The lowest version and limit. */
    private static final int MINIMUM = 1;

    /** The names a collection may have. */
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9._-]{1," + MAX_NAME_LENGTH + "}");

    /**
     * Validates the declaration.
     *
     * @param name             the collection name.
     * @param textVersion      the text version, at least 1.
     * @param batchSize        the texts per request.
     * @param maxBatchesPerRun the batches per sweep.
     * @param maxTextChars     the characters per text.
     * @param pageSize         the rows per scan page.
     * @param tenantScoped     whether every row belongs to a tenant.
     */
    public EmbeddingDefinition {

        Objects.requireNonNull(name, "name");

        if (!NAME.matcher(name).matches()) {

            throw new IllegalArgumentException("name must match [A-Za-z0-9._-]{1," + MAX_NAME_LENGTH + "}");
        }

        if (textVersion < MINIMUM) {

            throw new IllegalArgumentException("textVersion must be at least 1");
        }
        requireBetween(batchSize, MAX_BATCH_SIZE, "batchSize");
        requireBetween(maxBatchesPerRun, MAX_BATCHES_PER_RUN, "maxBatchesPerRun");
        requireBetween(maxTextChars, MAX_TEXT_CHARS, "maxTextChars");
        requireBetween(pageSize, MAX_PAGE_SIZE, "pageSize");
    }

    /**
     * Starts a definition with the default limits.
     *
     * {@snippet :
     *
     * EmbeddingDefinition definition = EmbeddingDefinition.of("tracks", 1);
     * }
     *
     * @param  name        the collection name.
     * @param  textVersion the text version, at least 1.
     * @return             the definition.
     */
    public static EmbeddingDefinition of(final String name, final int textVersion) {

        return new EmbeddingDefinition(name, textVersion, DEFAULT_BATCH_SIZE, DEFAULT_BATCHES_PER_RUN,
            DEFAULT_TEXT_CHARS, DEFAULT_PAGE_SIZE, false);
    }

    /**
     * Sets the texts per embedding request.
     *
     * {@snippet :
     *
     * EmbeddingDefinition definition = EmbeddingDefinition.of("tracks", 1).withBatchSize(20);
     * }
     *
     * @param  texts the texts per request, at most {@link #MAX_BATCH_SIZE}.
     * @return       the definition.
     */
    public EmbeddingDefinition withBatchSize(final int texts) {

        return new EmbeddingDefinition(name, textVersion, texts, maxBatchesPerRun, maxTextChars, pageSize,
            tenantScoped);
    }

    /**
     * Sets the batches one sweep may queue.
     *
     * {@snippet :
     *
     * EmbeddingDefinition definition = EmbeddingDefinition.of("tracks", 1).withMaxBatchesPerRun(2);
     * }
     *
     * @param  batches the batches, at most {@link #MAX_BATCHES_PER_RUN}.
     * @return         the definition.
     */
    public EmbeddingDefinition withMaxBatchesPerRun(final int batches) {

        return new EmbeddingDefinition(name, textVersion, batchSize, batches, maxTextChars, pageSize, tenantScoped);
    }

    /**
     * Sets the characters of a text that are embedded.
     *
     * {@snippet :
     *
     * EmbeddingDefinition definition = EmbeddingDefinition.of("tracks", 1).withMaxTextChars(500);
     * }
     *
     * @param  chars the characters, at most {@link #MAX_TEXT_CHARS}.
     * @return       the definition.
     */
    public EmbeddingDefinition withMaxTextChars(final int chars) {

        return new EmbeddingDefinition(name, textVersion, batchSize, maxBatchesPerRun, chars, pageSize, tenantScoped);
    }

    /**
     * Sets the rows one page of a scan reads.
     *
     * {@snippet :
     *
     * EmbeddingDefinition definition = EmbeddingDefinition.of("tracks", 1).withPageSize(200);
     * }
     *
     * @param  rows the rows, at most {@link #MAX_PAGE_SIZE}.
     * @return      the definition.
     */
    public EmbeddingDefinition withPageSize(final int rows) {

        return new EmbeddingDefinition(name, textVersion, batchSize, maxBatchesPerRun, maxTextChars, rows,
            tenantScoped);
    }

    /**
     * Declares that every row belongs to a tenant: the collection is swept and indexed one tenant at a time, under the
     * bound tenant only.
     *
     * {@snippet :
     *
     * EmbeddingDefinition definition = EmbeddingDefinition.of("notes", 1).withTenantScope();
     * }
     *
     * @return the definition.
     */
    public EmbeddingDefinition withTenantScope() {

        return new EmbeddingDefinition(name, textVersion, batchSize, maxBatchesPerRun, maxTextChars, pageSize, true);
    }

    private static void requireBetween(final int value, final int ceiling, final String label) {

        if (value < MINIMUM || value > ceiling) {

            throw new IllegalArgumentException(label + " must be between 1 and " + ceiling);
        }
    }
}
