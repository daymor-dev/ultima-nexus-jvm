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

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.StringJoiner;

import org.jspecify.annotations.Nullable;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;

/**
 * Converts between the neutral carriers and what the pgvector table holds.
 *
 * <p>
 * A vector travels as pgvector's text literal, {@code [0.1,0.2,...]}, and the
 * metadata as JSON text, both cast in SQL, so no driver-specific type is
 * needed. A hit carries its similarity under the {@value #SCORE_KEY} metadata
 * key.
 * </p>
 *
 * {@snippet :
 *
 * PgVectorCodec codec = new PgVectorCodec(settings);
 *
 * String literal = codec.vectorLiteral(new float[] {
 *     0.1F, 0.2F
 * });
 * }
 *
 * @author Malcolm Rozé
 * @see    PgVectorSql
 * @since  0.9.0
 */
public final class PgVectorCodec {

    /** The metadata key a search hit carries its similarity under. */
    public static final String SCORE_KEY = "score";

    /** The JSON type of the metadata column. */
    private static final TypeReference<Map<String, Object>> METADATA_TYPE = new TypeReference<>() {};

    /** Reads and writes the metadata JSON. */
    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    /** The table shape the vectors must match. */
    private final PgVectorSettings settings;

    /**
     * Creates a codec for a table.
     *
     * @param settings the table shape.
     */
    public PgVectorCodec(final PgVectorSettings settings) {

        this.settings = Objects.requireNonNull(settings, "settings");
    }

    /**
     * Renders a vector as pgvector's text literal after checking its length.
     *
     * @param  vector            the vector, never {@code null}.
     * @return                   the literal, such as {@code [0.1,0.2]}.
     * @throws AiClientException when the vector does not have the
     *                           dimension the table was created with.
     */
    public String vectorLiteral(final float... vector) {

        if (vector.length != settings.dimension()) {

            throw new AiClientException(
                "The embedding model '%s' returned %d dimensions but the pgvector table '%s' is declared vector(%d); "
                    .formatted(settings.model(), vector.length, settings.table(), settings.dimension())
                    + "set the dimension to the model's output size or use another table");
        }

        final StringJoiner joiner = new StringJoiner(",", "[", "]");

        for (final float component: vector) {

            joiner.add(Float.toString(component));
        }
        return joiner.toString();
    }

    /**
     * Checks that vectors supplied by the caller come from the store's model.
     *
     * @param  model             the model the caller names.
     * @throws AiClientException when it is not the model of the store.
     */
    public void requireModel(final String model) {

        if (!settings.model().equals(Objects.requireNonNull(model, "model"))) {

            throw new AiClientException(
                "The pgvector store holds vectors of the embedding model '%s' but the caller supplied vectors of '%s'; "
                    .formatted(settings.model(), model)
                    + "vectors of different models are not comparable");
        }
    }

    /**
     * Renders metadata as JSON text.
     *
     * @param  metadata the metadata, never {@code null}.
     * @return          the JSON text.
     */
    public String metadataJson(final Map<String, Object> metadata) {

        return MAPPER.writeValueAsString(metadata);
    }

    /**
     * Builds a search hit from a result row.
     *
     * @param  id       the row id.
     * @param  content  the document text.
     * @param  metadata the metadata JSON text, or {@code null}.
     * @param  score    the similarity of the hit.
     * @param  filter   the filter the row met, naming its tenant.
     * @return          the document, its metadata extended with
     *                  {@value #SCORE_KEY}.
     */
    public VectorDocument toDocument(
        final String id, final String content, final @Nullable String metadata, final double score,
        final MetadataFilter filter) {

        final Map<String, Object> merged = new LinkedHashMap<>(metadataOf(metadata));

        merged.put(SCORE_KEY, score);
        return new VectorDocument(id, content, Collections.unmodifiableMap(merged), filter.tenant());
    }

    /**
     * Reads the metadata JSON text of a row.
     *
     * {@snippet :
     *
     * Map<String, Object> metadata = codec.metadataOf("{\"owner\":\"ada\"}");
     * }
     *
     * @param  metadata the metadata JSON text, or {@code null}.
     * @return          the metadata in the stored key order, empty for {@code null} or blank text, unmodifiable.
     */
    public Map<String, Object> metadataOf(final @Nullable String metadata) {

        if (metadata == null || metadata.isBlank()) {

            return Map.of();
        }
        return Collections.unmodifiableMap(new LinkedHashMap<>(MAPPER.readValue(metadata, METADATA_TYPE)));
    }
}
