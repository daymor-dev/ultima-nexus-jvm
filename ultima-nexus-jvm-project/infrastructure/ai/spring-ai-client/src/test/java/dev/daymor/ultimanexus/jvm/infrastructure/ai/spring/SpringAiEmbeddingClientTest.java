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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ai.embedding.EmbeddingModel;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiClientException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;

/**
 * Unit tests for {@link SpringAiEmbeddingClient} — delegation to the embedding
 * model and translation of a model failure into the neutral exception.
 *
 * @author Malcolm Rozé
 */
@ExtendWith(MockitoExtension.class)
class SpringAiEmbeddingClientTest {

    /** A reusable text to embed. */
    private static final String TEXT = "embed me";

    /** The mocked Spring AI embedding model. */
    @Mock
    private EmbeddingModel embeddingModel;

    @Test
    void shouldReturnVectorWhenModelSucceeds() {

        final float[] vector = {
            0.1F, 0.2F
        };
        given(embeddingModel.embed(TEXT)).willReturn(vector);
        final SpringAiEmbeddingClient client = new SpringAiEmbeddingClient(embeddingModel, ModelAliases.NONE);

        final float[] result = client.embed(TEXT);

        assertThat(result).containsExactly(vector);
    }

    @Test
    void shouldTranslateFailureWhenModelThrows() {

        given(embeddingModel.embed(TEXT)).willThrow(new IllegalStateException("boom"));
        final SpringAiEmbeddingClient client = new SpringAiEmbeddingClient(embeddingModel, ModelAliases.NONE);

        assertThatThrownBy(() -> client.embed(TEXT)).isInstanceOf(AiClientException.class)
            .hasMessageContaining("embedding")
            .hasCauseInstanceOf(IllegalStateException.class);
    }
}
