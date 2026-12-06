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

import java.util.Objects;

/**
 * What the semantic-search service needs to know, bound from {@link SemanticSearchProperties}.
 *
 * @param  model               the embedding model of the store, part of every cache key.
 * @param  maxQueryLength      the longest query accepted, in characters.
 * @param  defaultLimit        how many items when the caller names none.
 * @param  maxLimit            the most items one search returns.
 * @param  similarityThreshold the minimum similarity a hit must reach.
 * @author                     Malcolm Rozé
 * @since                      0.9.0
 */
public record SemanticSearchSettings(
    String model, int maxQueryLength, int defaultLimit, int maxLimit, double similarityThreshold) {

    /**
     * Checks the bounds.
     *
     * @param model               the embedding model.
     * @param maxQueryLength      the longest query.
     * @param defaultLimit        the default result size.
     * @param maxLimit            the result cap.
     * @param similarityThreshold the similarity floor.
     */
    public SemanticSearchSettings {

        Objects.requireNonNull(model, "model");

        if (maxQueryLength < 1 || defaultLimit < 1 || maxLimit < defaultLimit) {

            throw new IllegalArgumentException("Need 1 <= defaultLimit <= maxLimit and 1 <= maxQueryLength");
        }
    }
}
