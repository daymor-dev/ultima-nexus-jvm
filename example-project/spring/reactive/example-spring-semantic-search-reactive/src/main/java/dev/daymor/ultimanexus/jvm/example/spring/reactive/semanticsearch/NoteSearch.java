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

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch.SemanticCollection;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * The notes collection of the semantic search: {@code GET /api/notes/semantic-search}.
 *
 * <p>
 * Two layers keep a caller to their own notes. {@link #scope} restricts the ranking to the caller's {@code owner}
 * metadata, so the nearest neighbours are the nearest among the caller's notes. {@link #visible} loads the ranked
 * notes through the generated {@link NoteService}, with the owner scope the framework resolves for the signed-in caller
 * from the security
 * context, so a note that changed hands since it was indexed is dropped.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class NoteSearch implements SemanticCollection<NoteView> {

    /** The generated, owner-scoped service. */
    private final NoteService notes;

    /**
     * Creates the collection.
     *
     * @param notes the generated, owner-scoped service.
     */
    public NoteSearch(final NoteService notes) {

        this.notes = notes;
    }

    @Override
    public String name() {

        return "notes";
    }

    @Override
    public Mono<MetadataFilter> scope(final @Nullable Principal caller) {

        return Mono.justOrEmpty(caller)
            .map(who -> MetadataFilter.of(MetadataFilter.Condition.equalTo(NoteEmbeddings.OWNER, who.getName())));
    }

    @Override
    public Mono<Map<String, NoteView>> visible(final List<String> ids, final @Nullable Principal caller) {

        // findById(id) without a scope is closed and finds nothing: the caller's scope is named explicitly.
        return notes.getOwnershipScopeResolver()
            .scopeFor(notes.getOwnershipPolicy())
            .flatMapMany(scope -> Flux.fromIterable(ids)
                .concatMap(id -> ReactorFlow.toMono(notes.findById(scope, UUID.fromString(id)))))
            .collectMap(note -> String.valueOf(note.getId()),
                note -> new NoteView(String.valueOf(note.getId()), String.valueOf(note.getText())));
    }
}
