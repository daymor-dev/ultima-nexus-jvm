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

import java.time.Duration;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * The {@code ultima-nexus.ai.semantic-search.*} properties.
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.ai.semantic-search.enabled=true
 * ultima-nexus.ai.semantic-search.limits.max-query-length=300
 * ultima-nexus.ai.semantic-search.limits.max-limit=100
 * ultima-nexus.ai.semantic-search.cache.max-size=1000
 * ultima-nexus.ai.semantic-search.cache.ttl=1h
 * }
 *
 * @param  enabled               whether the endpoint is registered; off by default.
 * @param  limits                the query length and result size bounds.
 * @param  similarityThreshold   the minimum similarity a hit must reach.
 * @param  requireAuthentication whether an anonymous caller is refused with {@code 401} before anything else; on by
 *                               default, because every search spends embedding quota.
 * @param  embeddingModel        the embedding model that keys the cache; defaults to
 *                               {@code ultima-nexus.ai.pgvector.embedding-model}, the model of the stored vectors.
 * @param  cache                 the query-vector cache bounds.
 * @author                       Malcolm Rozé
 * @since                        0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.ai.semantic-search")
public record SemanticSearchProperties(
    @DefaultValue("false") boolean enabled, @DefaultValue Limits limits,
    @DefaultValue("0.0") double similarityThreshold, @DefaultValue("true") boolean requireAuthentication,
    @Nullable String embeddingModel, @DefaultValue Cache cache) {

    /**
     * The service settings for a model.
     *
     * @param  storeModel the model of the pgvector store, used when {@link #embeddingModel()} is unset.
     * @return            the settings.
     */
    public SemanticSearchSettings settings(final String storeModel) {

        final String model;

        if (embeddingModel == null || embeddingModel.isBlank()) {

            model = storeModel;
        } else {

            model = embeddingModel;
        }
        return new SemanticSearchSettings(model, limits.maxQueryLength(), limits.defaultLimit(), limits.maxLimit(),
            similarityThreshold);
    }

    /**
     * The query length and result size bounds.
     *
     * @param maxQueryLength the longest query accepted, in characters.
     * @param defaultLimit   how many items when the caller names none.
     * @param maxLimit       the most items one search returns.
     */
    public record Limits(
        @DefaultValue("300") int maxQueryLength, @DefaultValue("20") int defaultLimit,
        @DefaultValue("100") int maxLimit) {}

    /**
     * The query-vector cache bounds.
     *
     * @param maxSize the most vectors kept.
     * @param ttl     how long a vector is kept.
     */
    public record Cache(@DefaultValue("1000") long maxSize, @DefaultValue("1h") Duration ttl) {}
}
