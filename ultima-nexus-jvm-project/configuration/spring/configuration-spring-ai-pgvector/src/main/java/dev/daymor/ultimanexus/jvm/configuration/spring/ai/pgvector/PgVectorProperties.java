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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.pgvector;

import org.jspecify.annotations.Nullable;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorIndexType;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorMetric;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.PgVectorSettings;

/**
 * Binds {@code ultima-nexus.ai.pgvector.*}.
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.ai.pgvector.enabled=true
 * ultima-nexus.ai.pgvector.dimension=768
 * ultima-nexus.ai.pgvector.embedding-model=gemini-embedding-001
 * ultima-nexus.ai.pgvector.metric=cosine
 * ultima-nexus.ai.pgvector.index=hnsw
 * }
 *
 * @param  enabled          whether the store is registered; off by default.
 * @param  table            the table holding the vectors.
 * @param  dimension        the dimension of the embedding model's output.
 * @param  metric           the distance the search ranks by.
 * @param  index            the index created on the vector column.
 * @param  embeddingModel   the embedding model id or alias every row is
 *                          stored under and every search is restricted to.
 * @param  initializeSchema whether the extension, table and index are
 *                          provisioned at startup; switch off when a
 *                          migration under a privileged role does it.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.ai.pgvector")
public record PgVectorProperties(
    @DefaultValue("false") boolean enabled, @DefaultValue("embedding_store") String table, int dimension,
    @DefaultValue("COSINE") PgVectorMetric metric, @DefaultValue("HNSW") PgVectorIndexType index,
    @Nullable String embeddingModel, @DefaultValue("true") boolean initializeSchema) {

    /**
     * Builds the validated table settings.
     *
     * @return the settings.
     */
    public PgVectorSettings settings() {

        if (embeddingModel == null || embeddingModel.isBlank()) {

            throw new IllegalStateException("ultima-nexus.ai.pgvector.embedding-model is required: vectors of "
                + "different models are not comparable, so the store is bound to exactly one model");
        }
        return new PgVectorSettings(table, dimension, metric, index, embeddingModel);
    }
}
