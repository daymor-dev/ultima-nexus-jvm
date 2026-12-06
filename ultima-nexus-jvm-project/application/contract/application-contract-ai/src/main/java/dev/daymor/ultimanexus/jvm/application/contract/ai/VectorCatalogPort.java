/*
 * Copyright (C) 2025 daymor.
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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * Optional companion of {@link VectorStorePort} that answers which documents
 * are stored, without a similarity search.
 *
 * <p>
 * An application uses it to find the documents that still need an embedding,
 * to count them for a status page, or to detect stored documents whose source
 * is gone. A store that cannot answer does not implement it.
 * </p>
 *
 * <p>
 * Every call reads one tenant's documents, or the shared ones: the filter or
 * the tenant argument names it, and no call reads across tenants.
 * </p>
 *
 * {@snippet :
 * VectorCatalogPort catalog = ...;
 * long stale = catalog.count(MetadataFilter.of(MetadataFilter.Condition.notEquals("textVersion", "7")));
 * List<String> stored = catalog.ids(MetadataFilter.none());
 * List<String> page = catalog.ids(MetadataFilter.none(), null, 500);
 * Map<String, Map<String, Object>> stamps = catalog.metadata(null, page);
 * long acme = catalog.count(MetadataFilter.none().withTenant("acme"));
 * }
 *
 * @author Malcolm Rozé
 * @see    MetadataFilter
 * @since  0.9.0
 */
public interface VectorCatalogPort {

    /** The most ids one page lists and one {@link #metadata(String, List)} call reads. */
    int MAX_PAGE = 1000;

    /**
     * Lists the ids of the stored documents that match the filter.
     *
     * @param  filter            the metadata filter, never {@code null}.
     * @return                   the ids in ascending order, never
     *                           {@code null}, possibly empty.
     * @throws AiClientException when the store call fails.
     */
    List<String> ids(MetadataFilter filter);

    /**
     * Lists one page of the ids of the stored documents that match the filter, after a given id.
     *
     * <p>
     * Keyset paging: pass the last id of a page to read the next one, so a long scan neither skips nor repeats a
     * document that stays stored, and never holds more than one page.
     * </p>
     *
     * {@snippet :
     *
     * List<String> next = catalog.ids(MetadataFilter.none(), "doc-0042", 500);
     * }
     *
     * @param  filter                   the metadata filter, never {@code null}.
     * @param  after                    the last id of the previous page, {@code null} for the first page.
     * @param  limit                    the most ids to list, between 1 and {@link #MAX_PAGE}.
     * @return                          the ids greater than {@code after}, in ascending order, never {@code null}.
     * @throws IllegalArgumentException when the limit is out of range.
     * @throws AiClientException        when the store call fails.
     */
    List<String> ids(MetadataFilter filter, @Nullable String after, int limit);

    /**
     * Reads the metadata of one tenant's stored documents among the given ids.
     *
     * {@snippet :
     *
     * Map<String, Object> stamp = catalog.metadata("acme", List.of("doc-1")).get("doc-1");
     * }
     *
     * @param  tenant                   the tenant whose documents are read, {@code null} for the shared documents.
     * @param  ids                      the ids, at most {@link #MAX_PAGE}, never {@code null}.
     * @return                          the metadata by id, for the ids that are stored; an id that is not stored is
     *                                  absent, never {@code null}.
     * @throws IllegalArgumentException when more than {@link #MAX_PAGE} ids are given.
     * @throws AiClientException        when the store call fails.
     */
    Map<String, Map<String, Object>> metadata(@Nullable String tenant, List<String> ids);

    /**
     * Counts the stored documents that match the filter.
     *
     * @param  filter            the metadata filter, never {@code null}.
     * @return                   the number of matching documents.
     * @throws AiClientException when the store call fails.
     */
    long count(MetadataFilter filter);
}
