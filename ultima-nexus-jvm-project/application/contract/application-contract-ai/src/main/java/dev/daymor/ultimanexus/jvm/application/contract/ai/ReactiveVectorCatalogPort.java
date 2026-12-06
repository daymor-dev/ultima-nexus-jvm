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
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

/**
 * Reactive peer of {@link VectorCatalogPort}.
 *
 * {@snippet :
 * ReactiveVectorCatalogPort catalog = ...;
 * Flow.Publisher<Long> stale = catalog.count(MetadataFilter.of(MetadataFilter.Condition.missing("embeddedAt")));
 * }
 *
 * @author Malcolm Rozé
 * @see    MetadataFilter
 * @since  0.9.0
 */
public interface ReactiveVectorCatalogPort {

    /**
     * Lists the ids of the stored documents that match the filter.
     *
     * @param  filter the metadata filter, never {@code null}.
     * @return        a publisher of the ids in ascending order, signalling
     *                {@link AiClientException} when the store call fails.
     */
    Flow.Publisher<List<String>> ids(MetadataFilter filter);

    /**
     * Lists one page of the ids of the stored documents that match the filter, after a given id; see
     * {@link VectorCatalogPort#ids(MetadataFilter, String, int)}.
     *
     * {@snippet :
     *
     * Flow.Publisher<List<String>> next = catalog.ids(MetadataFilter.none(), "doc-0042", 500);
     * }
     *
     * @param  filter the metadata filter, never {@code null}.
     * @param  after  the last id of the previous page, {@code null} for the first page.
     * @param  limit  the most ids to list, between 1 and {@link VectorCatalogPort#MAX_PAGE}.
     * @return        a publisher of the ids greater than {@code after} in ascending order, signalling
     *                {@link IllegalArgumentException} for a limit out of range and {@link AiClientException} when the
     *                store call fails.
     */
    Flow.Publisher<List<String>> ids(MetadataFilter filter, @Nullable String after, int limit);

    /**
     * Reads the metadata of one tenant's stored documents among the given ids; see
     * {@link VectorCatalogPort#metadata(String, List)}.
     *
     * {@snippet :
     *
     * Flow.Publisher<Map<String, Map<String, Object>>> stamps = catalog.metadata("acme", List.of("doc-1"));
     * }
     *
     * @param  tenant the tenant whose documents are read, {@code null} for the shared documents.
     * @param  ids    the ids, at most {@link VectorCatalogPort#MAX_PAGE}, never {@code null}.
     * @return        a publisher of the metadata by id for the stored ids, signalling {@link IllegalArgumentException}
     *                for too many ids and {@link AiClientException} when the store call fails.
     */
    Flow.Publisher<Map<String, Map<String, Object>>> metadata(@Nullable String tenant, List<String> ids);

    /**
     * Counts the stored documents that match the filter.
     *
     * @param  filter the metadata filter, never {@code null}.
     * @return        a publisher of the number of matching documents.
     */
    Flow.Publisher<Long> count(MetadataFilter filter);
}
