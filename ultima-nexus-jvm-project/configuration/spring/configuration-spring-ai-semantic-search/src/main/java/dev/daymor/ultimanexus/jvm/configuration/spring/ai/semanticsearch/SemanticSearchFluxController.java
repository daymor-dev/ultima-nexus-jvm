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
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/**
 * {@code GET /{collection}/semantic-search?q=&limit=} on WebFlux.
 *
 * <p>
 * The caller arrives as a {@code Mono<Principal>}, which WebFlux resolves from the reactive security context without
 * blocking; an anonymous request resolves to no principal.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
public class SemanticSearchFluxController {

    /** Answers the request. */
    private final SemanticSearchHandler handler;

    /**
     * Creates the controller.
     *
     * @param handler answers the request.
     */
    public SemanticSearchFluxController(final SemanticSearchHandler handler) {

        this.handler = handler;
    }

    /**
     * Searches a collection by meaning.
     *
     * @param  collection the route segment.
     * @param  query      the words to search for.
     * @param  limit      how many items at most, clamped to the configured cap.
     * @param  caller     the authenticated caller, if any.
     * @return            the typed answer.
     */
    @GetMapping("/{collection}/semantic-search")
    public Mono<ResponseEntity<Object>> search(
        @PathVariable final String collection, @RequestParam(name = "q", defaultValue = "") final String query,
        @RequestParam(name = "limit", required = false) final @Nullable Integer limit, final Mono<Principal> caller) {

        return caller.map(Optional::of)
            .defaultIfEmpty(Optional.empty())
            .flatMap(who -> handler.handle(collection, query, limit, who.orElse(null)));
    }
}
