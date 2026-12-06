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

import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;

/**
 * The typed answer of a semantic search; a client switches on {@link #mode()} and {@link #reason()} and never has to
 * parse a message.
 *
 * <p>
 * {@link #SEMANTIC} is the ranking by meaning. {@link #KEYWORD_FALLBACK} is the collection's own keyword search,
 * answering because the semantic one could not; {@link #reason()} says why. {@link #UNAVAILABLE} means it could not
 * and the collection has no fallback: the results are empty, and the HTTP status says whether to retry
 * ({@code 503}, or {@code 429} with {@code Retry-After} for an exhausted quota) or that the index is simply empty
 * ({@code 200}).
 * </p>
 *
 * {@snippet lang=json :
 * {
 *   "mode": "keyword-fallback",
 *   "reason": "ai_quota_exhausted",
 *   "resumeAt": "2026-11-01T00:00:00Z",
 *   "results": []
 * }
 * }
 *
 * @param  <T>      the item type of the collection.
 * @param  mode     one of {@link #SEMANTIC}, {@link #KEYWORD_FALLBACK}, {@link #UNAVAILABLE}.
 * @param  reason   why the semantic ranking was not used, {@code null} for {@link #SEMANTIC}.
 * @param  resumeAt when an exhausted quota refills, {@code null} otherwise.
 * @param  results  the ranked items, best first.
 * @author          Malcolm Rozé
 * @since           0.9.0
 */
public record SemanticSearchResult<T>(
    String mode, @Nullable String reason, @Nullable Instant resumeAt, List<SemanticHit<T>> results) {

    /** Ranked by meaning. */
    public static final String SEMANTIC = "semantic";

    /** Ranked by the collection's keyword search because the semantic ranking could not answer. */
    public static final String KEYWORD_FALLBACK = "keyword-fallback";

    /** Neither the semantic ranking nor a keyword fallback could answer. */
    public static final String UNAVAILABLE = "unavailable";

    /** No embedding model is configured on this server. */
    public static final String AI_UNAVAILABLE = "ai_unavailable";

    /** The free quota is spent for now. */
    public static final String AI_QUOTA_EXHAUSTED = "ai_quota_exhausted";

    /** The reason when the AI provider is overloaded or down. */
    public static final String AI_PROVIDER_UNAVAILABLE = AiClientException.PROVIDER_UNAVAILABLE_CODE;

    /** The reason when the AI provider limits requests. */
    public static final String AI_RATE_LIMITED = AiClientException.RATE_LIMITED_CODE;

    /** The reason when the AI provider answers any other error. */
    public static final String AI_UPSTREAM_ERROR = AiClientException.UPSTREAM_ERROR_CODE;

    /** The collection switched semantic search off. */
    public static final String SWITCHED_OFF = "switched_off";

    /** Nothing in the caller's scope is embedded yet. */
    public static final String NOTHING_EMBEDDED = "nothing_embedded";

    /**
     * Keeps an immutable copy of the results.
     *
     * @param mode     the mode.
     * @param reason   why it is not a semantic answer, or {@code null}.
     * @param resumeAt when the quota refills, or {@code null}.
     * @param results  the items, best first.
     */
    public SemanticSearchResult {

        results = List.copyOf(results);
    }

    /**
     * A ranking by meaning.
     *
     * @param  <T>     the item type.
     * @param  results the items, best first.
     * @return         the answer.
     */
    public static <T> SemanticSearchResult<T> semantic(final List<SemanticHit<T>> results) {

        return new SemanticSearchResult<>(SEMANTIC, null, null, results);
    }
}
