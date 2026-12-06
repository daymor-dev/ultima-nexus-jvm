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
import java.time.Instant;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * Maps a semantic search to its HTTP answer, the same on Spring MVC and on WebFlux.
 *
 * <p>
 * {@code 200} carries a {@link SemanticSearchResult} (semantic, keyword fallback, or an empty index). A collection
 * without a fallback answers a refusal with the result as the body and a status a client can act on: {@code 503}
 * for an unavailable AI or a switched-off collection, {@code 429} with {@code Retry-After} for a spent quota or a
 * rate-limiting provider, {@code 502} for any other error of the provider.
 * A bad query is a {@code 400} problem document with a {@code code} property, an anonymous caller {@code 401}, a
 * refused one {@code 403}, an unknown collection {@code 404}. The query text appears in no message.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class SemanticSearchHandler {

    /** The problem property naming the reason. */
    static final String CODE = "code";

    /** The problem property naming the longest query. */
    static final String MAX_LENGTH = "maxLength";

    /** The code of a request without credentials. */
    private static final String UNAUTHENTICATED = "unauthenticated";

    /** The detail of a request without credentials. */
    private static final String AUTH_REQUIRED = "Authentication is required";

    /** The collections by route segment. */
    private final Map<String, SemanticCollection<?>> collections;

    /** The search. */
    private final SemanticSearchService service;

    /** The longest query, repeated in the {@code 400} so a client can show it. */
    private final int maxQueryLength;

    /** Whether an anonymous caller is refused up front. */
    private final boolean requireAuthentication;

    /**
     * Creates the handler.
     *
     * @param collections           the collections by route segment.
     * @param service               the search.
     * @param maxQueryLength        the longest query.
     * @param requireAuthentication whether an anonymous caller is refused up front.
     */
    public SemanticSearchHandler(
        final Map<String, SemanticCollection<?>> collections, final SemanticSearchService service,
        final int maxQueryLength, final boolean requireAuthentication) {

        this.collections = Map.copyOf(collections);
        this.service = service;
        this.maxQueryLength = maxQueryLength;
        this.requireAuthentication = requireAuthentication;
    }

    /**
     * Answers one request.
     *
     * @param  collection the route segment.
     * @param  query      the {@code q} parameter.
     * @param  limit      the {@code limit} parameter, or {@code null}.
     * @param  caller     the authenticated caller, or {@code null}.
     * @return            the HTTP answer; never an error signal for a refusal the endpoint knows.
     */
    public Mono<ResponseEntity<Object>> handle(
        final String collection, final String query, final @Nullable Integer limit, final @Nullable Principal caller) {

        final SemanticCollection<?> found = collections.get(collection);

        if (found == null) {

            return Mono.just(problem(HttpStatus.NOT_FOUND, "unknown_collection", "No such collection"));
        }

        if (requireAuthentication && caller == null) {

            return Mono.just(problem(HttpStatus.UNAUTHORIZED, UNAUTHENTICATED, AUTH_REQUIRED));
        }
        return run(found, query, limit, caller);
    }

    private <T> Mono<ResponseEntity<Object>> run(
        final SemanticCollection<T> collection, final String query, final @Nullable Integer limit,
        final @Nullable Principal caller) {

        return service.search(collection, caller, query, limit)
            .map(SemanticSearchHandler::answer)
            .onErrorResume(QueryRejectedException.class, rejected -> Mono.just(rejected(rejected)))
            .onErrorResume(SemanticAccessDeniedException.class, denied -> Mono.just(denied(denied)))
            .onErrorResume(TenantRequiredException.class, missing -> Mono.just(
                problem(HttpStatus.BAD_REQUEST, TenantRequiredException.TENANT_REQUIRED_CODE, missing.getMessage())));
    }

    private static ResponseEntity<Object> answer(final SemanticSearchResult<?> result) {

        if (!SemanticSearchResult.UNAVAILABLE.equals(result.mode())) {

            return ResponseEntity.ok(result);
        }

        final String reason = String.valueOf(result.reason());

        return switch (reason) {

            case SemanticSearchResult.AI_QUOTA_EXHAUSTED, SemanticSearchResult.AI_RATE_LIMITED -> {

                final ResponseEntity.BodyBuilder builder = ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS);

                if (result.resumeAt() != null) {

                    builder.header(HttpHeaders.RETRY_AFTER, String.valueOf(secondsUntil(result.resumeAt())));
                }
                yield builder.body(result);
            }
            case SemanticSearchResult.NOTHING_EMBEDDED -> ResponseEntity.ok(result);
            case SemanticSearchResult.AI_UPSTREAM_ERROR -> ResponseEntity.status(HttpStatus.BAD_GATEWAY).body(result);
            default -> ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(result);
        };
    }

    private static long secondsUntil(final Instant resumeAt) {

        return Math.max(1, Duration.between(Instant.now(), resumeAt).toSeconds());
    }

    private ResponseEntity<Object> rejected(final QueryRejectedException rejected) {

        final ResponseEntity<Object> response = problem(HttpStatus.BAD_REQUEST, rejected.code(), rejected.getMessage());

        if (QueryRejectedException.TOO_LONG.equals(rejected.code())
            && response.getBody() instanceof ProblemDetail body) {

            body.setProperty(MAX_LENGTH, maxQueryLength);
        }
        return response;
    }

    private static ResponseEntity<Object> denied(final SemanticAccessDeniedException denied) {

        if (denied.authenticated()) {

            return problem(HttpStatus.FORBIDDEN, "forbidden", "You may not search this collection");
        }
        return problem(HttpStatus.UNAUTHORIZED, UNAUTHENTICATED, AUTH_REQUIRED);
    }

    private static ResponseEntity<Object> problem(final HttpStatus status, final String code, final String detail) {

        final ProblemDetail body = ProblemDetail.forStatusAndDetail(status, detail);
        body.setProperty(CODE, code);
        return ResponseEntity.status(status).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(body);
    }
}
