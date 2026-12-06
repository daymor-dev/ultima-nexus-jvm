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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.RowVersion;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;

/**
 * The payload of a batch job: the text version and the row identifiers, never a text.
 *
 * <p>
 * The dedupe key is the collection, the text version and a hash of the sorted identifiers, so two sweeps that pick the
 * same rows while the first batch still waits queue it once.
 * </p>
 *
 * <p>
 * A batch queued by an explicit request to embed rows again is marked {@code f} after the version: it embeds its rows
 * whatever their stored vector says, and its dedupe key differs from the one of the same rows queued by a sweep.
 * </p>
 *
 * @param textVersion the text version the batch was queued for.
 * @param ids         the row identifiers.
 * @param forced      whether the rows are embedded whatever their stored vector says.
 */
record IndexBatch(int textVersion, List<String> ids, boolean forced) {

    /** The bytes of the hash kept in the dedupe key. */
    private static final int KEY_BYTES = 16;

    /** The reason of a payload that does not parse. */
    private static final String MALFORMED = "The embedding batch payload is malformed.";

    /** The text after the version of a batch that embeds its rows whatever their stored vector says. */
    private static final String FORCED = "f";

    /** The text before the separator: the version, then the mark of a forced batch. */
    private static final Pattern HEADER = Pattern.compile("(\\d+)(f?)");

    /** Separates the version from the identifiers. */
    private static final char SEPARATOR = '|';

    /** Separates two identifiers. */
    private static final String ID_SEPARATOR = ",";

    /**
     * Copies the identifiers.
     *
     * @param textVersion the text version.
     * @param ids         the identifiers.
     * @param forced      whether the rows are embedded whatever their stored vector says.
     */
    IndexBatch {

        ids = List.copyOf(ids);
    }

    /**
     * A batch of the rows a sweep found pending.
     *
     * @param textVersion the text version.
     * @param ids         the identifiers.
     */
    IndexBatch(final int textVersion, final List<String> ids) {

        this(textVersion, ids, false);
    }

    /**
     * A batch whose rows are embedded whatever their stored vector says.
     *
     * @param  textVersion the text version.
     * @param  ids         the identifiers.
     * @return             the batch.
     */
    static IndexBatch forcedOf(final int textVersion, final List<String> ids) {

        return new IndexBatch(textVersion, ids, true);
    }

    /**
     * Writes the payload.
     *
     * @return {@code version|id,id,...}, with {@code f} after the version for a forced batch.
     */
    String encode() {

        return textVersion + marker() + SEPARATOR + String.join(ID_SEPARATOR, ids);
    }

    /**
     * The dedupe key of the batch.
     *
     * @param  source the collection name.
     * @return        {@code source:version:hash}.
     */
    String dedupeKey(final String source) {

        final List<String> sorted = ids.stream().sorted().toList();

        try {

            final byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(String.join(ID_SEPARATOR, sorted).getBytes(StandardCharsets.UTF_8));
            return source + ":" + textVersion + marker() + ":" + HexFormat.of().formatHex(digest, 0, KEY_BYTES);
        } catch (final NoSuchAlgorithmException missing) {

            throw new IllegalStateException("SHA-256 is required by every Java runtime", missing);
        }
    }

    /**
     * Reads a payload, refusing one that a sweep could not have written.
     *
     * @param  text   the payload.
     * @param  maxIds the batch size of the collection.
     * @return        the batch.
     */
    static IndexBatch decode(final String text, final int maxIds) {

        final int cut = text.indexOf(SEPARATOR);

        if (cut <= 0 || cut == text.length() - 1) {

            throw new NonRetryableJobException(MALFORMED);
        }

        final Matcher header = HEADER.matcher(text.substring(0, cut));

        if (!header.matches()) {

            throw new NonRetryableJobException(MALFORMED);
        }

        final List<String> ids = List.copyOf(new LinkedHashSet<>(List.of(text.substring(cut + 1).split(ID_SEPARATOR))));

        if (ids.size() > maxIds || ids.stream().anyMatch(id -> !valid(id))) {

            throw new NonRetryableJobException(MALFORMED);
        }
        return new IndexBatch(versionOf(header.group(1)), ids, !header.group(2).isEmpty());
    }

    private static int versionOf(final String digits) {

        try {

            return Integer.parseInt(digits);
        } catch (final NumberFormatException malformed) {

            throw new NonRetryableJobException(MALFORMED, malformed);
        }
    }

    private String marker() {

        if (forced) {

            return FORCED;
        }
        return "";
    }

    private static boolean valid(final String id) {

        try {

            RowVersion.requireId(id);
            return true;
        } catch (final IllegalArgumentException invalid) {

            return false;
        }
    }
}
