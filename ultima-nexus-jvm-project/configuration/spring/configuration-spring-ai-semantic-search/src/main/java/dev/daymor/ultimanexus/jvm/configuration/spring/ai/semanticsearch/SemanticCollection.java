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
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;

/**
 * A collection the semantic-search endpoint serves: what the documents of the vector store stand for, and who may see
 * which of them.
 *
 * <p>
 * The vector of a query is scope-free, so the cache separates tenants only; the <em>ranking</em> separates callers. The
 * endpoint
 * asks the collection twice. {@link #scope} narrows the ranking itself (typically the owner of the rows), so the
 * nearest neighbours are the nearest among the rows the caller may see. {@link #visible} then loads the ranked items
 * through the application's own scoped lookup (for an entity generated with {@code @OwnedBy}, its owned service), so
 * authorisation never rests on the metadata of the vector store alone: a row that moved, was deleted, or whose owner
 * changed after it was embedded is dropped.
 * </p>
 *
 * <p>
 * A collection whose documents each belong to a tenant (an embedding collection declared tenant-scoped) says so with
 * {@link #tenantScoped()}: the endpoint then ranks, counts and caches inside the tenant the request is bound to only,
 * whatever tenant the {@link #scope} names, and refuses a request bound to no tenant with {@code 400 tenant_required}.
 * A collection that is not tenant-scoped is ranked among the shared documents only, so it never reaches a tenant's
 * documents either.
 * </p>
 *
 * <p>
 * Documents are put into the store by the application under the item's identifier, with the scope in their
 * metadata (for example {@code owner}); the framework embeds nothing on its own.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * SemanticCollection<NoteView> notes(NoteService notes) {
 *
 *     return SemanticCollection.of("notes",
 *         caller -> Mono.justOrEmpty(caller).map(who -> MetadataFilter.of(Condition.equalTo("owner", who.getName()))),
 *         (ids, caller) -> notes.visibleTo(caller, ids));
 * }
 * }
 *
 * @param  <T> the item type returned to the client.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface SemanticCollection<T> {

    /**
     * The route segment: {@code GET /{name}/semantic-search}.
     *
     * @return a lower-case name of letters, digits and hyphens.
     */
    String name();

    /**
     * The metadata conditions the ranking is restricted to for this caller.
     *
     * @param  caller the authenticated caller, {@code null} when there is none.
     * @return        the conditions, {@link MetadataFilter#none()} for a collection everyone may search, or an
     *                empty publisher when this caller may not search the collection at all ({@code 403}).
     */
    Mono<MetadataFilter> scope(@Nullable Principal caller);

    /**
     * Loads the ranked items this caller may see.
     *
     * @param  ids    the identifiers of the ranked documents, best first.
     * @param  caller the authenticated caller, {@code null} when there is none.
     * @return        the visible items by identifier; an identifier missing from the map is dropped from the answer.
     */
    Mono<Map<String, T>> visible(List<String> ids, @Nullable Principal caller);

    /**
     * Whether every document of this collection belongs to a tenant, so a search runs inside the caller's tenant only.
     *
     * {@snippet :
     *
     * @Override
     * public boolean tenantScoped() {
     *
     *     return true;
     * }
     * }
     *
     * @return {@code false} (the default) for a collection of shared documents.
     */
    default boolean tenantScoped() {

        return false;
    }

    /**
     * Whether semantic search is currently on for this collection; checked on every request, so an administrator can
     * switch it off at run time.
     *
     * @return {@code true} unless switched off.
     */
    default boolean enabled() {

        return true;
    }

    /**
     * The collection's own keyword search, used when the semantic ranking cannot answer (no model, quota spent,
     * nothing embedded yet or switched off).
     *
     * @param  query  the normalised query text.
     * @param  limit  how many items at most.
     * @param  caller the authenticated caller, {@code null} when there is none.
     * @return        the hits, or an empty publisher (the default) for a collection without a fallback.
     */
    default Mono<List<SemanticHit<T>>> keyword(final String query, final int limit, final @Nullable Principal caller) {

        return Mono.empty();
    }

    /**
     * Creates a collection without a keyword fallback.
     *
     * @param  <T>     the item type.
     * @param  name    the route segment.
     * @param  scope   the ranking restriction for a caller.
     * @param  visible the scoped loader of ranked items.
     * @return         the collection.
     */
    static <T> SemanticCollection<T> of(final String name, final Scope scope, final Visible<T> visible) {

        return new SemanticCollection<>() {

            @Override
            public String name() {

                return name;
            }

            @Override
            public Mono<MetadataFilter> scope(final @Nullable Principal caller) {

                return scope.of(caller);
            }

            @Override
            public Mono<Map<String, T>> visible(final List<String> ids, final @Nullable Principal caller) {

                return visible.of(ids, caller);
            }
        };
    }

    /** The ranking restriction of {@link SemanticCollection#scope}. */
    @FunctionalInterface
    interface Scope {

        /**
         * Restricts the ranking for a caller.
         *
         * @param  caller the caller, or {@code null}.
         * @return        the conditions, or an empty publisher when the caller may not search.
         */
        Mono<MetadataFilter> of(@Nullable Principal caller);
    }

    /**
     * The scoped loader of {@link SemanticCollection#visible}.
     *
     * @param <T> the item type.
     */
    @FunctionalInterface
    interface Visible<T> {

        /**
         * Loads the ranked items a caller may see.
         *
         * @param  ids    the ranked identifiers, best first.
         * @param  caller the caller, or {@code null}.
         * @return        the visible items by identifier.
         */
        Mono<Map<String, T>> of(List<String> ids, @Nullable Principal caller);
    }
}
