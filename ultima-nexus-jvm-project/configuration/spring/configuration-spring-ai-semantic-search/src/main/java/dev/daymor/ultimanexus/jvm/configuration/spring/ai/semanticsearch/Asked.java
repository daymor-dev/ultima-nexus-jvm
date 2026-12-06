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
import java.time.Instant;
import java.util.List;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

/**
 * One semantic search as asked, checked: the normalised query, the clamped result size and the tenant the request is
 * bound to.
 *
 * @param query        the normalised query.
 * @param limit        the clamped result size.
 * @param tenant       the tenant the request is bound to, {@code null} for none.
 * @param tenantScoped whether the collection's documents belong to tenants.
 */
record Asked(String query, int limit, @Nullable String tenant, boolean tenantScoped) {

    /**
     * The search as asked, rejecting a bad query and a tenant-scoped collection searched with no tenant bound.
     *
     * @param  settings                the bounds.
     * @param  rawQuery                the query as typed.
     * @param  rawLimit                how many items at most, {@code null} for the default; clamped to
     *                                 {@code [1, maxLimit]}.
     * @param  tenant                  the tenant the request is bound to, {@code null} for none.
     * @param  tenantScoped            whether the collection's documents belong to tenants.
     * @return                         the search.
     * @throws QueryRejectedException  when the query is blank or too long.
     * @throws TenantRequiredException when the collection is tenant-scoped and no tenant is bound.
     */
    static Asked of(
        final SemanticSearchSettings settings, final String rawQuery, final @Nullable Integer rawLimit,
        final @Nullable String tenant, final boolean tenantScoped) {

        if (rawQuery.length() > settings.maxQueryLength()) {

            throw new QueryRejectedException(QueryRejectedException.TOO_LONG,
                "The query is longer than " + settings.maxQueryLength() + " characters");
        }

        final String query = QueryVectorCache.normalise(rawQuery);

        if (query.isEmpty()) {

            throw new QueryRejectedException(QueryRejectedException.BLANK, "The query is blank");
        }

        if (tenantScoped && tenant == null) {

            throw new TenantRequiredException();
        }
        return new Asked(query, limit(settings, rawLimit), tenant, tenantScoped);
    }

    private static int limit(final SemanticSearchSettings settings, final @Nullable Integer rawLimit) {

        if (rawLimit == null) {

            return settings.defaultLimit();
        }
        return Math.max(1, Math.min(rawLimit, settings.maxLimit()));
    }

    /**
     * The tenant whose documents are ranked: the bound one for a tenant-scoped collection, otherwise none.
     *
     * @return the tenant, {@code null} for the shared documents.
     */
    @Nullable
    String rowTenant() {

        if (tenantScoped) {

            return tenant;
        }
        return null;
    }

    /**
     * The answer when the semantic ranking cannot give one: the collection's keyword hits, or none.
     *
     * @param  <T>        the item type.
     * @param  collection the collection.
     * @param  caller     the authenticated caller, {@code null} when there is none.
     * @param  reason     why the ranking cannot answer.
     * @param  resumeAt   when the quota allows again, {@code null} when unknown or not a quota refusal.
     * @return            the typed answer.
     */
    <T> Mono<SemanticSearchResult<T>> fallback(
        final SemanticCollection<T> collection, final @Nullable Principal caller, final String reason,
        final @Nullable Instant resumeAt) {

        return collection.keyword(query, limit, caller)
            .map(hits -> new SemanticSearchResult<>(SemanticSearchResult.KEYWORD_FALLBACK, reason, resumeAt, hits))
            .defaultIfEmpty(new SemanticSearchResult<>(SemanticSearchResult.UNAVAILABLE, reason, resumeAt, List.of()));
    }
}
