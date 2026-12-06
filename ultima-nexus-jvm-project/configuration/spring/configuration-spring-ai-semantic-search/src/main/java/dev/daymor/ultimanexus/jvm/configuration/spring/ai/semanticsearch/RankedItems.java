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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.semanticsearch;

import java.security.Principal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;

/**
 * Turns the ranked documents of the vector store into items, through the collection's own scoped lookup, keeping the
 * rank.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RankedItems {

    /** The metadata key under which a store reports the similarity of a hit. */
    private static final String SCORE = "score";

    private RankedItems() {

        // Not instantiable
    }

    /**
     * Loads the ranked items the caller may see; a document the lookup does not return is dropped.
     *
     * @param  <T>        the item type.
     * @param  collection the collection.
     * @param  caller     the caller, or {@code null}.
     * @param  documents  the ranked documents, best first.
     * @return            the answer.
     */
    static <T> Mono<SemanticSearchResult<T>> load(
        final SemanticCollection<T> collection, final @Nullable Principal caller,
        final List<VectorDocument> documents) {

        final List<String> ids = documents.stream().map(VectorDocument::id).toList();

        return collection.visible(ids, caller).defaultIfEmpty(Map.of()).map(visible -> {

            final List<SemanticHit<T>> hits = new ArrayList<>(documents.size());

            for (final VectorDocument document: documents) {

                final T item = visible.get(document.id());

                if (item != null) {

                    hits.add(new SemanticHit<>(document.id(), scoreOf(document), item));
                }
            }
            return SemanticSearchResult.semantic(hits);
        });
    }

    private static @Nullable Double scoreOf(final VectorDocument document) {

        if (document.metadata().get(SCORE) instanceof final Number number) {

            return number.doubleValue();
        }
        return null;
    }
}
