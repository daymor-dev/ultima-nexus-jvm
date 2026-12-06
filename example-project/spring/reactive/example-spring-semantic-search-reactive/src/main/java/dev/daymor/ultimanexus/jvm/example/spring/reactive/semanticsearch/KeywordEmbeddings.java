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

package dev.daymor.ultimanexus.jvm.example.spring.reactive.semanticsearch;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * A stand-in for an embedding provider: four topics (rain, sun, music, food) and a text's vector counts how many words
 * of each it holds. A real application declares the provider's port instead (for example through
 * {@code starter-spring-ai}); nothing else changes.
 *
 * <p>
 * It counts the texts it embedded and can be told to fail, so a test can prove the query-vector cache and the typed
 * answers without a provider.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class KeywordEmbeddings implements ReactiveEmbeddingPort {

    /** The topic words, one list per dimension. */
    private static final List<List<String>> TOPICS
        = List.of(List.of("rain", "storm", "umbrella", "wet"), List.of("sun", "sunny", "beach", "warm"),
            List.of("music", "song", "songs", "guitar"), List.of("food", "pasta", "dinner", "recipe"));

    /** What every dimension starts from, so no vector is the zero vector. */
    private static final float BASELINE = 0.01F;

    /** How many texts were embedded. */
    private final AtomicInteger embedded = new AtomicInteger();

    /** How many requests were made, refused ones included. */
    private final AtomicInteger requests = new AtomicInteger();

    /** The failure the next embeddings signal, or none. */
    private final AtomicReference<@Nullable RuntimeException> failure = new AtomicReference<>();

    /**
     * How many texts were embedded so far.
     *
     * @return the count.
     */
    public int embeddings() {

        return embedded.get();
    }

    /**
     * How many embedding requests were made, refused ones included.
     *
     * @return the count.
     */
    public int calls() {

        return requests.get();
    }

    /**
     * Makes every following embedding fail, or recover.
     *
     * @param error the failure to signal, or {@code null} to recover.
     */
    public void failWith(final @Nullable RuntimeException error) {

        failure.set(error);
    }

    @Override
    public Flow.Publisher<AiResponse<List<float[]>>> embedAll(final @Nullable String model, final List<String> texts) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            requests.incrementAndGet();

            final RuntimeException error = failure.get();

            if (error != null) {

                return Mono.error(error);
            }
            embedded.addAndGet(texts.size());
            return Mono.just(AiResponse.unmetered(texts.stream().map(KeywordEmbeddings::vectorOf).toList()));
        }));
    }

    private static float[] vectorOf(final String text) {

        final float[] vector = new float[TOPICS.size()];
        Arrays.fill(vector, BASELINE);

        for (final String word: text.toLowerCase(Locale.ROOT).split("\\W+")) {

            for (int topic = 0; topic < TOPICS.size(); topic++) {

                if (TOPICS.get(topic).contains(word)) {

                    vector[topic] += 1.0F;
                }
            }
        }
        return vector;
    }
}
