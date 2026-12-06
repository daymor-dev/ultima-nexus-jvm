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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;

/**
 * The text of a batch job: the prompt version and the row identifiers, never a field value.
 *
 * @param version the prompt version the batch was queued for.
 * @param ids     the row identifiers.
 * @param mode    how the batch reads its rows when it runs.
 */
record BatchPayload(int version, List<String> ids, BatchMode mode) {

    /** The longest identifier. */
    static final int MAX_ID_LENGTH = 100;

    /** The bytes of the digest kept in the dedupe key. */
    private static final int KEY_BYTES = 16;

    /** The failure text of a payload that cannot be read. */
    private static final String MALFORMED = "The enrichment batch payload is malformed.";

    /** The identifiers a batch may hold. */
    private static final Pattern ID = Pattern.compile("[A-Za-z0-9._:@-]{1," + MAX_ID_LENGTH + "}");

    /** The text before the separator: the version, then the mode suffix. */
    private static final Pattern HEADER = Pattern.compile("(\\d+)([a-z]*)");

    /** Separates the version from the identifiers. */
    private static final char SEPARATOR = '|';

    /** Separates the identifiers. */
    private static final char ID_SEPARATOR = ',';

    BatchPayload {

        ids = List.copyOf(ids);
    }

    BatchPayload(final int version, final List<String> ids) {

        this(version, ids, BatchMode.PENDING);
    }

    static boolean valid(final String id) {

        return ID.matcher(id).matches();
    }

    String encode() {

        return version + mode.suffix() + SEPARATOR + String.join(String.valueOf(ID_SEPARATOR), ids);
    }

    String dedupeKey(final String source) {

        final List<String> sorted = ids.stream().sorted().toList();

        try {

            final byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(String.join(String.valueOf(ID_SEPARATOR), sorted).getBytes(StandardCharsets.UTF_8));

            return source + ":" + version + mode.suffix() + ":" + HexFormat.of().formatHex(digest, 0, KEY_BYTES);
        } catch (final NoSuchAlgorithmException missing) {

            throw new IllegalStateException("SHA-256 is required by every Java runtime", missing);
        }
    }

    static BatchPayload decode(final String text, final int maxIds) {

        final int cut = text.indexOf(SEPARATOR);

        if (cut <= 0) {

            throw new NonRetryableJobException(MALFORMED);
        }

        final Matcher header = HEADER.matcher(text.substring(0, cut));

        if (!header.matches()) {

            throw new NonRetryableJobException(MALFORMED);
        }

        final BatchMode mode
            = BatchMode.ofSuffix(header.group(2)).orElseThrow(() -> new NonRetryableJobException(MALFORMED));

        final List<String> ids = new ArrayList<>(
            new LinkedHashSet<>(List.of(text.substring(cut + 1).split(String.valueOf(ID_SEPARATOR)))));

        if (ids.size() > maxIds || ids.stream().anyMatch(id -> !valid(id))) {

            throw new NonRetryableJobException(MALFORMED);
        }
        return new BatchPayload(versionOf(header.group(1)), ids, mode);
    }

    private static int versionOf(final String digits) {

        try {

            return Integer.parseInt(digits);
        } catch (final NumberFormatException malformed) {

            throw new NonRetryableJobException(MALFORMED, malformed);
        }
    }

    // Every identifier must be storable in a payload, and one request may ask for no more rows than one run queues.
    static Optional<EnrichmentRequestException> refusalOf(
        final EnrichmentDefinition definition, final List<String> asked) {

        EnrichmentRequestException.@Nullable Reason refused = null;

        if (asked.size() > definition.batchSize() * definition.maxBatchesPerRun()) {

            refused = EnrichmentRequestException.Reason.TOO_MANY_IDS;
        } else if (asked.stream().anyMatch(id -> !valid(id))) {

            refused = EnrichmentRequestException.Reason.INVALID_ID;
        }
        return Optional.ofNullable(refused).map(EnrichmentRequestException::of);
    }

    // An identifier a source returns must fit a payload: a source breaking that is a defect, never a row to skip.
    static String checked(final String id) {

        if (!valid(id)) {

            throw new IllegalStateException(
                "An enrichment source returned an identifier outside [A-Za-z0-9._:@-]{1,100}.");
        }
        return id;
    }
}
