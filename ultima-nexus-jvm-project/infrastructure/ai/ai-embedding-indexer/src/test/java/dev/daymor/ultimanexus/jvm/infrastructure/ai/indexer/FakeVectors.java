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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.indexer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.ai.MetadataFilter;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorCatalogPort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.ReactiveVectorStorePort;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorDocument;
import dev.daymor.ultimanexus.jvm.application.contract.ai.VectorQuery;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * An in-memory vector store of one embedding model, keeping each tenant's documents apart as the real store does: it
 * records each embedding request and can be told to refuse the next ones.
 */
final class FakeVectors implements ReactiveVectorStorePort, ReactiveVectorCatalogPort {

    /** The partition of the shared documents. */
    private static final String SHARED = "";

    /** The stored documents by tenant partition, then by identifier. */
    private final Map<String, Map<String, VectorDocument>> stored = new TreeMap<>();

    /** The texts of each embedding request. */
    private final List<List<String>> embedRequests = new ArrayList<>();

    /** The refusals the next requests signal, in order. */
    private final List<RuntimeException> refusals = new ArrayList<>();

    private static String partition(final @Nullable String tenant) {

        return Objects.requireNonNullElse(tenant, SHARED);
    }

    void refuseNext(final RuntimeException refusal) {

        refusals.add(refusal);
    }

    List<List<String>> requests() {

        return List.copyOf(embedRequests);
    }

    /**
     * The shared documents by identifier.
     *
     * @return the documents.
     */
    Map<String, VectorDocument> documents() {

        return documents(null);
    }

    /**
     * One tenant's documents by identifier.
     *
     * @param  tenant the tenant, {@code null} for the shared documents.
     * @return        the documents.
     */
    Map<String, VectorDocument> documents(final @Nullable String tenant) {

        return Map.copyOf(of(tenant));
    }

    void putForeign(final String id, final Map<String, Object> metadata) {

        putForeign(null, id, metadata);
    }

    void putForeign(final @Nullable String tenant, final String id, final Map<String, Object> metadata) {

        of(tenant).put(id, new VectorDocument(id, "foreign", metadata, tenant));
    }

    private Map<String, VectorDocument> of(final @Nullable String tenant) {

        return stored.computeIfAbsent(partition(tenant), key -> new TreeMap<>());
    }

    @Override
    public Flow.Publisher<Void> add(final List<VectorDocument> documents) {

        return ReactorFlow.toFlow(Mono.defer(() -> {

            embedRequests.add(documents.stream().map(VectorDocument::text).toList());

            if (!refusals.isEmpty()) {

                return Mono.error(refusals.removeFirst());
            }
            documents.forEach(document -> of(document.tenant()).put(document.id(), document));
            return Mono.empty();
        }));
    }

    @Override
    public Flow.Publisher<List<VectorDocument>> search(final VectorQuery query) {

        return ReactorFlow.toFlow(Mono.just(List.of()));
    }

    @Override
    public Flow.Publisher<Void> delete(final @Nullable String tenant, final List<String> ids) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> ids.forEach(of(tenant)::remove)));
    }

    @Override
    public Flow.Publisher<List<String>> ids(final MetadataFilter filter) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> of(filter.tenant()).values()
            .stream()
            .filter(document -> matches(document, filter))
            .map(VectorDocument::id)
            .toList()));
    }

    @Override
    public
        Flow.Publisher<List<String>> ids(final MetadataFilter filter, final @Nullable String after, final int limit) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> of(filter.tenant()).values()
            .stream()
            .filter(document -> matches(document, filter))
            .map(VectorDocument::id)
            .filter(id -> after == null || id.compareTo(after) > 0)
            .limit(limit)
            .toList()));
    }

    @Override
    public Flow.Publisher<Map<String, Map<String, Object>>> metadata(
        final @Nullable String tenant, final List<String> ids) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> {

            final Map<String, VectorDocument> mine = of(tenant);
            final Map<String, Map<String, Object>> found = new LinkedHashMap<>();
            ids.stream().filter(mine::containsKey).forEach(id -> found.put(id, mine.get(id).metadata()));
            return found;
        }));
    }

    @Override
    public Flow.Publisher<Long> count(final MetadataFilter filter) {

        return ReactorFlow.toFlow(Mono.fromSupplier(
            () -> of(filter.tenant()).values().stream().filter(document -> matches(document, filter)).count()));
    }

    private static boolean matches(final VectorDocument document, final MetadataFilter filter) {

        return filter.conditions()
            .stream()
            .allMatch(condition -> condition.operator() == MetadataFilter.Operator.EQUALS
                && String.valueOf(condition.value()).equals(String.valueOf(document.metadata().get(condition.key()))));
    }
}
