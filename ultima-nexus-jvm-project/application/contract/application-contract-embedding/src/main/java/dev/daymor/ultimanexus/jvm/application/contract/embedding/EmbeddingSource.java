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

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

/**
 * Declares one collection whose rows are kept embedded in the vector store.
 *
 * <p>
 * The application owns what only it knows: which rows exist, the version of each row's text, how the text is built and
 * which metadata travels beside the vector (for example the owner a search is scoped to). The indexer owns the rest:
 * finding the new, changed and missing rows, batching them, the quota, the job queue, retries, restart safety, removing
 * the vectors of rows that are gone and counting. A source is a bean; declaring it is what turns the indexing on for
 * its collection.
 * </p>
 *
 * {@snippet :
 *
 * final class TrackTexts implements EmbeddingSource<TrackText> {
 *
 *     public EmbeddingDefinition definition() {
 *
 *         return EmbeddingDefinition.of("tracks", 1).withBatchSize(50);
 *     }
 *
 *     // versions, rows, existing, idOf, versionOf, text, metadata
 * }
 * }
 *
 * @param  <I> the row, or the projection of it, whose text is embedded.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface EmbeddingSource<I> {

    /** The metadata key holding the collection name; reserved. */
    String COLLECTION_KEY = "indexCollection";

    /** The metadata key holding the text and row versions the vector was made from; reserved. */
    String VERSION_KEY = "indexVersion";

    /** The metadata key holding the instant the vector was stored; reserved. */
    String INDEXED_AT_KEY = "indexedAt";

    /** The metadata keys the indexer writes itself. */
    Set<String> RESERVED_KEYS = Set.of(COLLECTION_KEY, VERSION_KEY, INDEXED_AT_KEY);

    /**
     * Returns the declaration.
     *
     * {@snippet :
     *
     * String name = source.definition().name();
     * }
     *
     * @return the immutable definition.
     */
    EmbeddingDefinition definition();

    /**
     * Reads one page of the live rows that have a text to embed, with their versions, ordered by identifier.
     *
     * <p>
     * Keyset paging: the indexer passes the identifier of the last row of the previous page. A row with nothing to
     * embed
     * (no text) is left out, so its vector, if any, is removed like the vector of a deleted row.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<RowVersion> page = source.versions("4f6c1e0a-0d0b-4bfa-9d1e-3f0e2c1b7a55", 500);
     * }
     *
     * @param  after the identifier of the last row of the previous page, {@code null} for the first page.
     * @param  limit the most rows to emit.
     * @return       the rows whose identifier follows {@code after}, in ascending identifier order.
     */
    Flow.Publisher<RowVersion> versions(@Nullable String after, int limit);

    /**
     * Reads the rows among the given identifiers that still exist.
     *
     * <p>
     * It is what makes a job safe to run twice and late: the text is read when the batch runs, never copied into the
     * job.
     * </p>
     *
     * {@snippet :
     *
     * Flow.Publisher<TrackText> rows = source.rows(List.of("1", "2"));
     * }
     *
     * @param  ids the identifiers of a queued batch.
     * @return     the rows that still exist.
     */
    Flow.Publisher<I> rows(List<String> ids);

    /**
     * Reads which of the given identifiers are still live rows with a text to embed.
     *
     * {@snippet :
     *
     * Flow.Publisher<String> live = source.existing(List.of("1", "2"));
     * }
     *
     * @param  ids the identifiers of stored vectors.
     * @return     those that are still rows of the collection with a text; the vectors of the others are removed.
     */
    Flow.Publisher<String> existing(List<String> ids);

    /**
     * Returns the identifier of a row.
     *
     * {@snippet :
     *
     * String id = source.idOf(row);
     * }
     *
     * @param  row the row.
     * @return     its identifier, as {@link #versions} lists it.
     */
    String idOf(I row);

    /**
     * Returns the version of a row's text, as {@link #versions} lists it.
     *
     * {@snippet :
     *
     * String version = source.versionOf(row);
     * }
     *
     * @param  row the row.
     * @return     its version.
     */
    String versionOf(I row);

    /**
     * Builds the text that is embedded for a row.
     *
     * <p>
     * It is sent to the embedding provider: include only what may leave the system. The indexer cuts it to
     * {@link EmbeddingDefinition#maxTextChars()}; a blank text is not embedded.
     * </p>
     *
     * {@snippet :
     *
     * String text = source.text(row);
     * }
     *
     * @param  row the row.
     * @return     the text.
     */
    String text(I row);

    /**
     * Returns the metadata stored beside the row's vector, for example the owner a semantic search is scoped to.
     *
     * {@snippet :
     *
     * Map<String, String> metadata = source.metadata(row);
     * }
     *
     * @param  row the row.
     * @return     the metadata; keys match {@code [A-Za-z][A-Za-z0-9_]{0,63}}, values hold at most 200 characters, and
     *             the {@link #RESERVED_KEYS} are refused. Empty by default.
     */
    default Map<String, String> metadata(final I row) {

        return Map.of();
    }

    /**
     * Tells whether the collection is indexed now.
     *
     * <p>
     * It is read at every sweep, every requested index and every batch run, so an application can switch the indexing
     * on and off at run time (a feature flag, a plan, a maintenance window) without removing the source. While it is
     * {@code false} nothing is read, queued, embedded or removed: sweeps answer {@code PAUSED}, batches already queued
     * end without embedding, and the stored vectors stay as they are until it is {@code true} again.
     * </p>
     *
     * {@snippet :
     *
     * boolean on = source.enabled();
     * }
     *
     * @return {@code true} (the default) to index, {@code false} to pause the collection.
     */
    default boolean enabled() {

        return true;
    }
}
