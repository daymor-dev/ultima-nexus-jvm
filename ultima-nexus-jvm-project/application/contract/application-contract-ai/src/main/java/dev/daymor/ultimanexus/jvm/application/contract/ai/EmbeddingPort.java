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

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Outbound port the generated AI output adapter calls to embed text into a
 * dense vector.
 *
 * <p>
 * The seam between the framework and whichever embedding model is active. The
 * default implementation forwards to Spring AI's {@code EmbeddingModel}; the
 * returned {@code float[]} is the embedding of the input text in the model's
 * vector space, suitable for similarity comparison or storage in a
 * {@link VectorStorePort}. The generated adapter depends only on this
 * vendor-neutral port, so the embedding backend is swappable without
 * regenerating.
 * </p>
 *
 * {@snippet :
 * EmbeddingPort embeddingPort = ...;
 * float[] vector = embeddingPort.embed(document.text());
 * }
 *
 * @author Malcolm Rozé
 * @see    VectorStorePort
 * @since  0.9.0
 */
@FunctionalInterface
public interface EmbeddingPort {

    /**
     * Embeds the given text into a dense vector.
     *
     * @param  text              the text to embed, never {@code null}.
     * @return                   the embedding vector, never {@code null}.
     * @throws AiClientException when the call fails with a transport or
     *                           model-side error.
     */
    float[] embed(String text);

    /**
     * Embeds several texts, in one provider request when the backend can.
     *
     * <p>
     * A provider request is what counts against a quota, so a caller embedding
     * a library of texts should hand them over in batches of the provider's
     * limit rather than one by one. The default embeds the texts one at a time
     * and reports no usage; the Spring AI backend sends one request and reads
     * the provider's token counts.
     * </p>
     *
     * {@snippet :
     *
     * AiResponse<List<float[]>> batch = embeddingPort.embedAll(null, List.of("first track", "second track"));
     *
     * float[] first = batch.value().get(0);
     * }
     *
     * @param  model             the embedding model id or alias for this call,
     *                           or {@code null}/blank for the backend default.
     * @param  texts             the texts to embed, never {@code null}.
     * @return                   one vector per text in the same order, with the
     *                           reported usage.
     * @throws AiClientException when the call fails with a transport or
     *                           model-side error.
     */
    default AiResponse<List<float[]>> embedAll(final @Nullable String model, final List<String> texts) {

        final List<float[]> vectors = new ArrayList<>(texts.size());

        for (final String text: texts) {

            vectors.add(embed(text));
        }

        return AiResponse.unmetered(List.copyOf(vectors));
    }
}
