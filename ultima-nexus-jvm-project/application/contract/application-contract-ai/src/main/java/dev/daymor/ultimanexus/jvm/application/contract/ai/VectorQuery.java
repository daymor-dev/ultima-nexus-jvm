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

import java.util.Objects;

/**
 * A vendor-neutral similarity-search query against a vector store.
 *
 * <p>
 * The immutable carrier handed to {@link VectorStorePort#search}. It names the
 * {@code text} to match (the active backend embeds it and compares against
 * stored vectors), the maximum number of hits {@code topK}, and a minimum
 * {@code similarityThreshold} below which hits are discarded. How the
 * similarity is computed and the vectors are indexed are the backend's
 * concern, so no vector-database type leaks into the core.
 * </p>
 *
 * {@snippet :
 *
 * VectorQuery query = VectorQuery.of("how do I reset my password", 5);
 *
 * List<VectorDocument> hits = vectorStorePort.search(query);
 * }
 *
 * @param  text                the query text to match against stored
 *                             documents.
 * @param  topK                the maximum number of hits to return; must be
 *                             positive.
 * @param  similarityThreshold the minimum similarity score a hit must reach,
 *                             in {@code [0.0, 1.0]}; {@code 0.0} keeps all
 *                             {@code topK} hits.
 * @param  filter              the metadata conditions every hit must meet,
 *                             applied while ranking so the {@code topK} hits
 *                             are the nearest among the rows that qualify;
 *                             {@link MetadataFilter#none()} keeps every row.
 * @author                     Malcolm Rozé
 * @see                        VectorStorePort
 * @since                      0.9.0
 */
public record VectorQuery(String text, int topK, double similarityThreshold, MetadataFilter filter) {

    /** The default number of hits returned when none is given. */
    private static final int DEFAULT_TOP_K = 4;

    /**
     * Canonical constructor enforcing a non-null text and a positive
     * {@code topK}.
     *
     * @param text                the query text.
     * @param topK                the maximum number of hits.
     * @param similarityThreshold the minimum similarity score.
     * @param filter              the metadata conditions every hit must meet.
     */
    public VectorQuery {

        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(filter, "filter");

        if (topK <= 0) {

            throw new IllegalArgumentException("topK must be positive: " + topK);
        }
    }

    /**
     * Creates a query that keeps every row, whatever its metadata.
     *
     * @param text                the query text.
     * @param topK                the maximum number of hits.
     * @param similarityThreshold the minimum similarity score.
     */
    public VectorQuery(final String text, final int topK, final double similarityThreshold) {

        this(text, topK, similarityThreshold, MetadataFilter.none());
    }

    /**
     * Returns this query restricted to the rows that meet a filter.
     *
     * @param  restriction the metadata conditions every hit must meet.
     * @return             the restricted query.
     */
    public VectorQuery withFilter(final MetadataFilter restriction) {

        return new VectorQuery(text, topK, similarityThreshold, restriction);
    }

    /**
     * Creates a query with the default {@code topK} and no similarity floor.
     *
     * @param  text the query text to match against stored documents.
     * @return      the query.
     */
    public static VectorQuery of(final String text) {

        return new VectorQuery(text, DEFAULT_TOP_K, 0.0);
    }

    /**
     * Creates a query with an explicit {@code topK} and no similarity floor.
     *
     * @param  text the query text to match against stored documents.
     * @param  topK the maximum number of hits to return.
     * @return      the query.
     */
    public static VectorQuery of(final String text, final int topK) {

        return new VectorQuery(text, topK, 0.0);
    }
}
