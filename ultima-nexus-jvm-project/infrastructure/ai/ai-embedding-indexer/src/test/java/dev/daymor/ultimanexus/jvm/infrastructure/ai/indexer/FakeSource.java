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
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;

import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.EmbeddingSource;
import dev.daymor.ultimanexus.jvm.application.contract.embedding.RowVersion;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * An in-memory collection of notes: the rows, their versions and owners, and a switch that makes it list a page again.
 */
final class FakeSource implements EmbeddingSource<FakeSource.Note> {

    /** The metadata key of the owner. */
    static final String OWNER = "owner";

    /** The rows by identifier, in identifier order. */
    private final Map<String, Note> notes = new TreeMap<>();

    /** The declaration. */
    private final EmbeddingDefinition declaration;

    /** The extra metadata every row carries. */
    private Map<String, String> extra = Map.of();

    /** Whether the source ignores the page cursor. */
    private boolean repeating;

    /** Whether the source is switched on. */
    private boolean on = true;

    FakeSource(final EmbeddingDefinition definition) {

        this.declaration = definition;
    }

    void put(final String id, final String version, final String text) {

        notes.put(id, new Note(id, version, text, "ada"));
    }

    void remove(final String id) {

        notes.remove(id);
    }

    void extraMetadata(final Map<String, String> metadata) {

        this.extra = Map.copyOf(metadata);
    }

    void switchTo(final boolean enabled) {

        this.on = enabled;
    }

    @Override
    public boolean enabled() {

        return on;
    }

    void repeatPages() {

        this.repeating = true;
    }

    @Override
    public EmbeddingDefinition definition() {

        return declaration;
    }

    @Override
    public Flow.Publisher<RowVersion> versions(final @Nullable String after, final int limit) {

        final List<RowVersion> page = new ArrayList<>();

        for (final Note note: notes.values()) {

            if ((after == null || repeating || note.id().compareTo(after) > 0) && page.size() < limit) {

                page.add(new RowVersion(note.id(), note.version()));
            }
        }
        return ReactorFlow.toFlow(Flux.fromIterable(page));
    }

    @Override
    public Flow.Publisher<Note> rows(final List<String> ids) {

        return ReactorFlow.toFlow(Flux.fromIterable(ids).filter(notes::containsKey).map(notes::get));
    }

    @Override
    public Flow.Publisher<String> existing(final List<String> ids) {

        return ReactorFlow.toFlow(Flux.fromIterable(ids).filter(notes::containsKey));
    }

    @Override
    public String idOf(final Note row) {

        return row.id();
    }

    @Override
    public String versionOf(final Note row) {

        return row.version();
    }

    @Override
    public String text(final Note row) {

        return row.text();
    }

    @Override
    public Map<String, String> metadata(final Note row) {

        if (!extra.isEmpty()) {

            return extra;
        }
        return Map.of(OWNER, row.owner());
    }

    /**
     * A row.
     *
     * @param id      the identifier.
     * @param version the version.
     * @param text    the text.
     * @param owner   the owner.
     */
    record Note(String id, String version, String text, String owner) {}
}
