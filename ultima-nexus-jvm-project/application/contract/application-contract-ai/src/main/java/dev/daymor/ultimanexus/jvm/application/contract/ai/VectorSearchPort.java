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

package dev.daymor.ultimanexus.jvm.application.contract.ai;

import java.util.List;

/**
 * Outbound port ranking stored documents against a vector the caller already
 * holds, instead of embedding a text on every search.
 *
 * <p>
 * A caller that caches the vector of a repeated query (a search box, a
 * semantic-search endpoint) embeds once and ranks many times through this
 * port. The vector must come from the store's own embedding model: vectors of
 * different models are not comparable, and the store refuses a vector of the
 * wrong dimension. The ranking covers only the documents of the tenant the
 * filter names, or the shared documents when it names none, so another
 * tenant's documents never take a place, a score or a count in the hits.
 * </p>
 *
 * {@snippet :
 * VectorSearchPort store = ...;
 * MetadataFilter mine = MetadataFilter.of(MetadataFilter.Condition.equalTo("owner", "alice")).withTenant("acme");
 * List<VectorDocument> hits = store.searchByVector(vector, 10, 0.0, mine);
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveVectorSearchPort
 * @see    VectorQuery
 * @since  0.9.0
 */
public interface VectorSearchPort {

    /**
     * Ranks the documents of the store's model by similarity to a vector.
     *
     * @param  vector              the query vector, from the store's embedding model.
     * @param  topK                the maximum number of hits; must be positive.
     * @param  similarityThreshold the minimum similarity a hit must reach.
     * @param  filter              the metadata conditions every hit must meet, applied while ranking.
     * @return                     the hits, best first, each carrying its similarity under the {@code score} key.
     * @throws AiClientException   when the vector has the wrong dimension or the store fails.
     */
    List<VectorDocument> searchByVector(float[] vector, int topK, double similarityThreshold, MetadataFilter filter);
}
