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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.semanticsearch;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.RowVersion;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Keeps the notes searchable by meaning: the framework's embedding indexer embeds every note with a body, again when it
 * changes, and removes the vector of a note that is deleted.
 *
 * <p>
 * The application says only what it knows: the notes, read with SQL; the version of a note's text, here an MD5 of the
 * body and the owner so a change of either is seen; the text to embed; and the {@code owner} metadata the semantic
 * search restricts the ranking to ({@link NoteSearch#scope}). Everything else, the batching, the job queue, the retries
 * and the counts, is the indexer's.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class NoteEmbeddings implements EmbeddingSource<NoteEmbeddings.NoteText> {

    /** The collection name, the run-now path segment. */
    public static final String NAME = "notes";

    /** The metadata key holding the owner. */
    static final String OWNER = "owner";

    /** The identifier column. */
    private static final String ID = "id";

    /** The version column. */
    private static final String VERSION = "version";

    /** The texts per embedding request. */
    private static final int BATCH = 20;

    /** The characters of a note that are embedded. */
    private static final int TEXT_CHARS = 1000;

    /** The bind name of the requested identifiers. */
    private static final String IDS = "ids";

    /** The live notes with a body, one page after an identifier. */
    private static final String VERSIONS_SQL
        = """
          SELECT id::text AS id, md5(text || coalesce("owner", '')) AS version FROM note
           WHERE text <> '' AND id::text > :after ORDER BY id::text LIMIT :limit""";

    /** The notes among some identifiers, with what their text is made of. */
    private static final String ROWS_SQL
        = """
          SELECT id::text AS id, md5(text || coalesce("owner", '')) AS version, text, "owner" FROM note
           WHERE id::text IN (:ids)""";

    /** The identifiers among some that are still notes with a body. */
    private static final String EXISTING_SQL
        = "SELECT id::text AS id FROM note WHERE text <> '' AND id::text IN (:ids)";

    /** The reactive client. */
    private final DatabaseClient client;

    /**
     * Creates the source.
     *
     * @param databaseClient the reactive client.
     */
    public NoteEmbeddings(final DatabaseClient databaseClient) {

        this.client = databaseClient;
    }

    @Override
    public EmbeddingDefinition definition() {

        return EmbeddingDefinition.of(NAME, 1).withBatchSize(BATCH).withMaxTextChars(TEXT_CHARS);
    }

    @Override
    public Flow.Publisher<RowVersion> versions(final @Nullable String after, final int limit) {

        return ReactorFlow.toFlow(client.sql(VERSIONS_SQL)
            .bind("after", Objects.requireNonNullElse(after, ""))
            .bind("limit", limit)
            .map(row -> new RowVersion(Objects.requireNonNull(row.get(ID, String.class)),
                Objects.requireNonNull(row.get(VERSION, String.class))))
            .all());
    }

    @Override
    public Flow.Publisher<NoteText> rows(final List<String> ids) {

        return ReactorFlow.toFlow(client.sql(ROWS_SQL)
            .bind(IDS, ids)
            .map(row -> new NoteText(Objects.requireNonNull(row.get(ID, String.class)),
                Objects.requireNonNull(row.get(VERSION, String.class)),
                Objects.requireNonNull(row.get("text", String.class)), row.get(OWNER, String.class)))
            .all());
    }

    @Override
    public Flow.Publisher<String> existing(final List<String> ids) {

        return ReactorFlow.toFlow(client.sql(EXISTING_SQL)
            .bind(IDS, ids)
            .map(row -> Objects.requireNonNull(row.get(ID, String.class)))
            .all());
    }

    @Override
    public String idOf(final NoteText row) {

        return row.id();
    }

    @Override
    public String versionOf(final NoteText row) {

        return row.version();
    }

    @Override
    public String text(final NoteText row) {

        return row.text();
    }

    @Override
    public Map<String, String> metadata(final NoteText row) {

        if (row.owner() == null) {

            return Map.of();
        }
        return Map.of(OWNER, row.owner());
    }

    /**
     * What a note's vector is made from.
     *
     * @param id      the note's identifier.
     * @param version the MD5 of its body and owner.
     * @param text    its body.
     * @param owner   the subject it belongs to.
     */
    public record NoteText(String id, String version, String text, @Nullable String owner) {}
}
