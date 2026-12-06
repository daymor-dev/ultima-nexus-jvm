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

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.RowVersion;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A collection read from a real table with SQL, the way an application writes its source: the version is a counter
 * the application bumps on every change of the text, and a row without text is not listed.
 */
final class NoteTable implements EmbeddingSource<NoteTable.Note> {

    /** The table the notes live in. */
    static final String TABLE = "it_note";

    /** The version column. */
    private static final String VERSION = "version";

    /** The reactive client. */
    private final DatabaseClient client;

    /** The declaration. */
    private final EmbeddingDefinition declaration;

    NoteTable(final DatabaseClient databaseClient, final EmbeddingDefinition definition) {

        this.client = databaseClient;
        this.declaration = definition;
    }

    @Override
    public EmbeddingDefinition definition() {

        return declaration;
    }

    @Override
    public Flow.Publisher<RowVersion> versions(final @Nullable String after, final int limit) {

        return ReactorFlow.toFlow(client
            .sql("SELECT id, version FROM " + TABLE + " WHERE body <> '' AND id > :after ORDER BY id LIMIT :limit")
            .bind("after", Objects.requireNonNullElse(after, ""))
            .bind("limit", limit)
            .map(row -> new RowVersion(Objects.requireNonNull(row.get("id", String.class)),
                String.valueOf(row.get(VERSION, Integer.class))))
            .all());
    }

    @Override
    public Flow.Publisher<Note> rows(final List<String> ids) {

        return ReactorFlow.toFlow(client.sql("SELECT id, version, body FROM " + TABLE + " WHERE id IN (:ids)")
            .bind("ids", ids)
            .map(row -> new Note(Objects.requireNonNull(row.get("id", String.class)),
                Objects.requireNonNull(row.get(VERSION, Integer.class)),
                Objects.requireNonNull(row.get("body", String.class))))
            .all());
    }

    @Override
    public Flow.Publisher<String> existing(final List<String> ids) {

        return ReactorFlow.toFlow(client.sql("SELECT id FROM " + TABLE + " WHERE body <> '' AND id IN (:ids)")
            .bind("ids", ids)
            .map(row -> Objects.requireNonNull(row.get("id", String.class)))
            .all());
    }

    @Override
    public String idOf(final Note row) {

        return row.id();
    }

    @Override
    public String versionOf(final Note row) {

        return String.valueOf(row.version());
    }

    @Override
    public String text(final Note row) {

        return row.body();
    }

    /**
     * A row of the table.
     *
     * @param id      the identifier.
     * @param version the version of the text.
     * @param body    the text.
     */
    record Note(String id, int version, String body) {}
}
