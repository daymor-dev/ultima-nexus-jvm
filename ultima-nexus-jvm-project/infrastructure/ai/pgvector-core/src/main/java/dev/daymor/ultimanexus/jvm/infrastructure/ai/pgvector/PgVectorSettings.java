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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * How the pgvector table is shaped and which embedding model its rows belong
 * to.
 *
 * <p>
 * The dimension, the table name and the distance are fixed when the table is
 * created. The {@code model} is stored with every row and every search is
 * restricted to it: vectors of different models are not comparable, so a store
 * is bound to exactly one model and never mixes them.
 * </p>
 *
 * {@snippet :
 *
 * PgVectorSettings settings = new PgVectorSettings("embedding_store", 768, PgVectorMetric.COSINE,
 *     PgVectorIndexType.HNSW, "gemini-embedding-001");
 * }
 *
 * @param  table     the table name; a plain SQL identifier.
 * @param  dimension the number of dimensions of every vector; positive and at
 *                   most 16000, the largest pgvector can store.
 * @param  metric    the distance the search ranks by.
 * @param  index     the index created on the embedding column.
 * @param  model     the embedding model id or alias stored with every row and
 *                   passed to the embedding port; never blank.
 * @author           Malcolm Rozé
 * @see              PgVectorSchema
 * @since            0.9.0
 */
public record PgVectorSettings(
    String table, int dimension, PgVectorMetric metric, PgVectorIndexType index, String model) {

    /** The largest dimension pgvector stores in a {@code vector} column. */
    public static final int MAX_DIMENSION = 16_000;

    /** What a table name may look like, so it can be placed in a statement safely. */
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_][A-Za-z0-9_]{0,62}");

    /**
     * Canonical constructor validating every component.
     *
     * @param table     the table name.
     * @param dimension the vector dimension.
     * @param metric    the distance.
     * @param index     the index type.
     * @param model     the embedding model.
     */
    public PgVectorSettings {

        Objects.requireNonNull(table, "table");
        Objects.requireNonNull(metric, "metric");
        Objects.requireNonNull(index, "index");
        Objects.requireNonNull(model, "model");

        if (!IDENTIFIER.matcher(table).matches()) {

            throw new IllegalArgumentException("table must be a plain SQL identifier: " + table);
        }

        if (dimension <= 0 || dimension > MAX_DIMENSION) {

            throw new IllegalArgumentException("dimension must be in [1, " + MAX_DIMENSION + "]: " + dimension);
        }

        if (model.isBlank()) {

            throw new IllegalArgumentException("model must not be blank");
        }
    }
}
