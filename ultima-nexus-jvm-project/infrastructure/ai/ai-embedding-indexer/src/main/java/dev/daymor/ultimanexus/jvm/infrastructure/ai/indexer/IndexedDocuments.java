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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.RowVersion;
import dev.daymor.ultimanexus.jvm.application.contract.job.NonRetryableJobException;

/**
 * Builds the documents of a batch: the rows whose vector is not current, with their text cut to the collection's
 * bound, the source's metadata checked against its contract, and the index's own keys.
 */
final class IndexedDocuments {

    /** The longest metadata value. */
    static final int MAX_METADATA_VALUE = 200;

    /** The start of a contract violation. */
    private static final String SOURCE = "The embedding source ";

    /** The metadata keys a source may write. */
    private static final Pattern METADATA_KEY = Pattern.compile("[A-Za-z][A-Za-z0-9_]{0,63}");

    private IndexedDocuments() {

        // Not instantiable
    }

    /**
     * The documents to store for the rows of a batch whose vector is not current and whose text is not blank.
     *
     * @param  <I>       the row type.
     * @param  source    the collection.
     * @param  rows      the rows of the batch that still exist.
     * @param  stored    the metadata of their stored vectors, read under the tenant.
     * @param  indexedAt the instant to stamp.
     * @param  tenant    the tenant the rows belong to and the documents are stored under, {@code null} for a
     *                   collection that is not tenant-scoped.
     * @return           the documents.
     */
    static <I> List<VectorDocument> of(
        final EmbeddingSource<I> source, final List<I> rows, final Map<String, Map<String, Object>> stored,
        final String indexedAt, final @Nullable String tenant) {

        final EmbeddingDefinition definition = source.definition();
        final List<VectorDocument> documents = new ArrayList<>();

        for (final I row: rows) {

            final RowVersion version = versionOf(source, row);
            final String text = cut(source.text(row), definition.maxTextChars());

            if (IndexMarks.of(definition, version.version(), stored.get(version.id())).pending() && !text.isBlank()) {

                final Map<String, Object> metadata = metadata(source, row, version, indexedAt);
                documents.add(new VectorDocument(version.id(), text, metadata, tenant));
            }
        }
        return documents;
    }

    private static <I> RowVersion versionOf(final EmbeddingSource<I> source, final I row) {

        try {

            return new RowVersion(source.idOf(row), source.versionOf(row));
        } catch (final IllegalArgumentException invalid) {

            throw new NonRetryableJobException(SOURCE
                + source.definition().name()
                + " returned a row identifier or version "
                + "outside its contract.", invalid);
        }
    }

    private static <I> Map<String, Object> metadata(
        final EmbeddingSource<I> source, final I row, final RowVersion version, final String indexedAt) {

        final Map<String, Object> metadata = new LinkedHashMap<>();

        for (final Map.Entry<String, String> entry: source.metadata(row).entrySet()) {

            if (!METADATA_KEY.matcher(entry.getKey()).matches()
                || EmbeddingSource.RESERVED_KEYS.contains(entry.getKey())
                || entry.getValue().length() > MAX_METADATA_VALUE) {

                throw new NonRetryableJobException(SOURCE
                    + source.definition().name()
                    + " returned metadata outside its contract: keys match [A-Za-z][A-Za-z0-9_]{0,63}, values hold at "
                    + "most 200 characters, and the index keys are reserved.");
            }
            metadata.put(entry.getKey(), entry.getValue());
        }
        metadata.put(EmbeddingSource.COLLECTION_KEY, source.definition().name());
        metadata.put(EmbeddingSource.VERSION_KEY, IndexMarks.mark(source.definition(), version.version()));
        metadata.put(EmbeddingSource.INDEXED_AT_KEY, indexedAt);
        return metadata;
    }

    /**
     * Cuts a text to a number of characters without splitting a surrogate pair.
     *
     * @param  text the text.
     * @param  max  the most characters.
     * @return      the text, cut.
     */
    static String cut(final String text, final int max) {

        if (text.length() <= max) {

            return text;
        }

        int end = max;

        if (Character.isHighSurrogate(text.charAt(end - 1))) {

            end--;
        }
        return text.substring(0, end);
    }
}
