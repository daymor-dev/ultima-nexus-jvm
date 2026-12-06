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
import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;

/**
 * A handler over two owners' notes, shared by the MVC and the WebFlux controller tests.
 *
 * @author Malcolm Rozé
 */
final class SearchFixture {

    /** The owner metadata key. */
    static final String OWNER = "owner";

    /** The route segment of the collection. */
    static final String NOTES = "notes";

    /** The longest query accepted. */
    static final int MAX_QUERY = 20;

    /** The store and model. */
    private final FakeVectors store;

    /** The handler. */
    private final SemanticSearchHandler searchHandler;

    SearchFixture() {

        store = new FakeVectors().word("sad", 1.0F, 0.0F)
            .word("sad songs", 1.0F, 0.0F)
            .store("a1", "sad", Map.of(OWNER, "alice"))
            .store("b1", "sad", Map.of(OWNER, "bob"));
        final SemanticSearchService service = new SemanticSearchService(store, store, store,
            new QueryVectorCache(10, Duration.ofHours(1)), new SemanticSearchSettings("model-a", MAX_QUERY, 5, 5, 0.0));
        searchHandler = new SemanticSearchHandler(Map.of(NOTES, collection()), service, MAX_QUERY, true);
    }

    /**
     * The handler under test.
     *
     * @return the handler.
     */
    SemanticSearchHandler handler() {

        return searchHandler;
    }

    /**
     * The store, to make the provider fail.
     *
     * @return the fake model and store.
     */
    FakeVectors vectors() {

        return store;
    }

    private static SemanticCollection<String> collection() {

        return new SemanticCollection<>() {

            @Override
            public String name() {

                return NOTES;
            }

            @Override
            public Mono<MetadataFilter> scope(final @Nullable Principal caller) {

                if (caller != null && "mallory".equals(caller.getName())) {

                    return Mono.empty();
                }
                return Mono.justOrEmpty(caller)
                    .map(who -> MetadataFilter.of(MetadataFilter.Condition.equalTo(OWNER, who.getName())));
            }

            @Override
            public Mono<Map<String, String>> visible(final List<String> ids, final @Nullable Principal caller) {

                return Mono.just(Map.of("a1", "note of alice", "b1", "note of bob"));
            }
        };
    }
}
