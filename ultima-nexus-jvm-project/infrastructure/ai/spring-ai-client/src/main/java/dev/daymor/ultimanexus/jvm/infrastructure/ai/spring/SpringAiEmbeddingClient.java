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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.spring;

import java.util.List;

import org.jspecify.annotations.Nullable;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingOptions;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.AiUsage;
import dev.daymor.ultimanexus.jvm.application.contract.ai.EmbeddingPort;

/**
 * {@link EmbeddingPort} backed by Spring AI's {@link EmbeddingModel}.
 *
 * <p>
 * Embeds text into a dense vector through the configured embedding model,
 * translating any Spring AI failure into the neutral {@link AiClientException}
 * so no Spring AI type leaks through the port.
 * </p>
 *
 * {@snippet :
 *
 * EmbeddingPort port = new SpringAiEmbeddingClient(embeddingModel);
 *
 * float[] vector = port.embed(document.text());
 * }
 *
 * @author Malcolm Rozé
 * @see    EmbeddingPort
 * @since  0.9.0
 */
public final class SpringAiEmbeddingClient implements EmbeddingPort {

    /** The failure message. */
    private static final String EMBEDDING_FAILED = "AI embedding failed";

    /** The embedding model the text is embedded through. */
    private final EmbeddingModel embeddingModel;

    /** Resolves the per-call model name. */
    private final ModelAliases modelAliases;

    /**
     * Creates a backend over the given embedding model.
     *
     * @param model   the embedding model, never {@code null}.
     * @param aliases the aliases resolving a call's model name.
     */
    public SpringAiEmbeddingClient(final EmbeddingModel model, final ModelAliases aliases) {

        this.embeddingModel = model;
        this.modelAliases = aliases;
    }

    @Override
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    public float[] embed(final String text) {

        try {

            return embeddingModel.embed(text);
        } catch (final RuntimeException exception) {

            throw ProviderFailure.translate(EMBEDDING_FAILED, exception);
        }
    }

    @Override
    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    public AiResponse<List<float[]>> embedAll(final @Nullable String model, final List<String> texts) {

        final @Nullable String resolved = modelAliases.resolve(model);
        final EmbeddingOptions.Builder options = EmbeddingOptions.builder();

        if (resolved != null) {

            options.model(resolved);
        }

        final EmbeddingResponse response;

        try {

            response = embeddingModel.call(new EmbeddingRequest(texts, options.build()));
        } catch (final RuntimeException exception) {

            throw ProviderFailure.translate(EMBEDDING_FAILED, exception);
        }

        final List<float[]> vectors = response.getResults().stream().map(Embedding::getOutput).toList();

        if (vectors.size() != texts.size()) {

            throw new AiClientException(
                "AI embedding returned " + vectors.size() + " vectors for " + texts.size() + " texts");
        }

        return new AiResponse<>(vectors, usageOf(response), modelOf(response, resolved));
    }

    private static AiUsage usageOf(final EmbeddingResponse response) {

        if (response.getMetadata() == null) {

            return AiUsage.NONE;
        }

        return SpringAiUsage.of(response.getMetadata().getUsage());
    }

    private static String modelOf(final EmbeddingResponse response, final @Nullable String resolved) {

        if (response.getMetadata() != null && !response.getMetadata().getModel().isEmpty()) {

            return response.getMetadata().getModel();
        }

        if (resolved == null) {

            return "";
        }

        return resolved;
    }
}
