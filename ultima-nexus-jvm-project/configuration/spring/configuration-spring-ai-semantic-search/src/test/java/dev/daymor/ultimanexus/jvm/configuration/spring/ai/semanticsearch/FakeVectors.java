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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.AiResponse;
import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveEmbeddingPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorSearchPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * An in-memory embedding model and vector store: a word's vector is looked up, a search is a cosine ranking over the
 * rows that meet the filter. Like the real store it keeps each tenant's rows apart and reads only the rows of the
 * tenant
 * a call names, or the shared rows. It counts the calls the service makes.
 *
 * @author Malcolm Rozé
 */
final class FakeVectors implements ReactiveEmbeddingPort, ReactiveVectorSearchPort, ReactiveVectorCatalogPort {

    /** The metadata key of a hit's similarity. */
    private static final String SCORE = "score";

    /** The vector of every known word. */
    private final Map<String, float[]> words = new LinkedHashMap<>();

    /** The stored rows by tenant partition, then by id. */
    private final Map<String, Map<String, VectorDocument>> rows = new LinkedHashMap<>();

    /** The vector of every stored row by tenant partition, then by id. */
    private final Map<String, Map<String, float[]>> vectors = new LinkedHashMap<>();

    /** How many texts were embedded. */
    private final AtomicInteger embedded = new AtomicInteger();

    /** The texts that were embedded. */
    private final List<String> embeddedTexts = new ArrayList<>();

    /** The failure the next embedding signals, or {@code null}. */
    private final AtomicReference<RuntimeException> failure = new AtomicReference<>();

    /**
     * Teaches the model a word.
     *
     * @param  word   the word.
     * @param  vector its vector.
     * @return        this fake.
     */
    FakeVectors word(final String word, final float... vector) {

        words.put(word, vector);
        return this;
    }

    /**
     * Stores a row under a word's vector.
     *
     * @param  id       the id.
     * @param  word     the word whose vector the row gets.
     * @param  metadata the row's metadata.
     * @return          this fake.
     */
    FakeVectors store(final String id, final String word, final Map<String, Object> metadata) {

        return storeFor(null, id, word, metadata);
    }

    /**
     * Stores a row of a tenant under a word's vector.
     *
     * @param  tenant   the tenant, {@code null} for a shared row.
     * @param  id       the id.
     * @param  word     the word whose vector the row gets.
     * @param  metadata the row's metadata.
     * @return          this fake.
     */
    FakeVectors storeFor(
        final @Nullable String tenant, final String id, final String word, final Map<String, Object> metadata) {

        rowsOf(tenant).put(id, new VectorDocument(id, word, metadata, tenant));
        vectors.computeIfAbsent(partition(tenant), key -> new LinkedHashMap<>()).put(id, words.get(word));
        return this;
    }

    private static String partition(final @Nullable String tenant) {

        return Objects.requireNonNullElse(tenant, "");
    }

    private Map<String, VectorDocument> rowsOf(final @Nullable String tenant) {

        return rows.computeIfAbsent(partition(tenant), key -> new LinkedHashMap<>());
    }

    /**
     * Makes every embedding fail.
     *
     * @param error the failure to signal, {@code null} to recover.
     */
    void failWith(final RuntimeException error) {

        failure.set(error);
    }

    int embeddings() {

        return embedded.get();
    }

    List<String> texts() {

        return List.copyOf(embeddedTexts);
    }

    @Override
    public Flow.Publisher<AiResponse<List<float[]>>> embedAll(final String model, final List<String> texts) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            embedded.addAndGet(texts.size());
            embeddedTexts.addAll(texts);

            final RuntimeException error = failure.get();

            if (error != null) {

                return Mono.error(error);
            }
            return Mono.just(AiResponse.unmetered(texts.stream().map(words::get).toList()));
        }));
    }

    @Override
    public Flow.Publisher<List<VectorDocument>> searchByVector(
        final float[] vector, final int topK, final double similarityThreshold, final MetadataFilter filter) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> rowsOf(filter.tenant()).values()
            .stream()
            .filter(row -> matches(row, filter))
            .map(row -> scored(row, cosine(vector, vectors.get(partition(filter.tenant())).get(row.id()))))
            .filter(row -> (Double) row.metadata().get(SCORE) >= similarityThreshold)
            .sorted(Comparator.comparing((VectorDocument row) -> (Double) row.metadata().get(SCORE)).reversed())
            .limit(topK)
            .toList()));
    }

    @Override
    public Flow.Publisher<List<String>> ids(final MetadataFilter filter) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> rowsOf(filter.tenant()).values()
            .stream()
            .filter(row -> matches(row, filter))
            .map(VectorDocument::id)
            .toList()));
    }

    @Override
    public
        Flow.Publisher<List<String>> ids(final MetadataFilter filter, final @Nullable String after, final int limit) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> rowsOf(filter.tenant()).values()
            .stream()
            .filter(row -> matches(row, filter))
            .map(VectorDocument::id)
            .filter(id -> after == null || id.compareTo(after) > 0)
            .sorted()
            .limit(limit)
            .toList()));
    }

    @Override
    public Flow.Publisher<Map<String, Map<String, Object>>> metadata(
        final @Nullable String tenant, final List<String> ids) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            final Map<String, VectorDocument> mine = rowsOf(tenant);
            final Map<String, Map<String, Object>> stored = new LinkedHashMap<>();

            ids.stream().filter(mine::containsKey).forEach(id -> stored.put(id, mine.get(id).metadata()));
            return stored;
        }));
    }

    @Override
    public Flow.Publisher<Long> count(final MetadataFilter filter) {

        return ReactorFlow.toFlow(Mono
            .fromSupplier(() -> rowsOf(filter.tenant()).values().stream().filter(row -> matches(row, filter)).count()));
    }

    private static boolean matches(final VectorDocument row, final MetadataFilter filter) {

        return filter.conditions()
            .stream()
            .allMatch(condition -> condition.operator() == MetadataFilter.Operator.EQUALS
                && condition.value().equals(String.valueOf(row.metadata().get(condition.key()))));
    }

    private static VectorDocument scored(final VectorDocument row, final double score) {

        final Map<String, Object> metadata = new LinkedHashMap<>(row.metadata());
        metadata.put(SCORE, score);
        return new VectorDocument(row.id(), row.text(), metadata, row.tenant());
    }

    private static double cosine(final float[] left, final float... right) {

        double dot = 0;
        double leftNorm = 0;
        double rightNorm = 0;

        for (int index = 0; index < left.length; index++) {

            dot += left[index] * right[index];
            leftNorm += left[index] * left[index];
            rightNorm += right[index] * right[index];
        }
        return dot / Math.sqrt(leftNorm * rightNorm);
    }
}
