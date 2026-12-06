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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.pgvector.jdbc;

import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;

/**
 * Deterministic three-dimensional embeddings for known words.
 *
 * @author Malcolm Rozé
 */
final class FakeEmbeddings implements EmbeddingPort {

    /** The vector of every known word. */
    private static final Map<String, float[]> VECTORS = Map.of("cat", new float[] {
        1.0F, 0.0F, 0.0F
    }, "kitten", new float[] {
        0.9F, 0.1F, 0.0F
    }, "car", new float[] {
        0.0F, 1.0F, 0.0F
    }, "wrong", new float[] {
        1.0F, 0.0F
    });

    @Override
    public float[] embed(final String text) {

        return VECTORS.get(text);
    }

    @Override
    public AiResponse<List<float[]>> embedAll(final String model, final List<String> texts) {

        return AiResponse.unmetered(texts.stream().map(this::embed).toList());
    }
}
