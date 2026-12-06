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

package dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Flow;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichedItem;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentStamp;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Rejection;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Reprocessing;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * An in-memory source: rows are {@code id -> title}, a stored genre removes the row from the pending set, a rejected
 * row is hidden.
 */
// A test fake of a source with a wide interface: every method is one of the interface's.
@SuppressWarnings("PMD.TooManyMethods")
class FakeSource implements EnrichmentSource<String, Vocabulary, Answer, String> {

    /** The one field the fake source sends. */
    static final String TITLE = "title";

    /** The only genre this source accepts. */
    static final Set<String> VOCABULARY = Set.of("jazz", "rock");

    /** The context step. */
    private final FakeContext contextStep = new FakeContext();

    /** The rows by id. */
    private final Map<String, String> titles = new LinkedHashMap<>();

    /** The stored genres by id. */
    private final Map<String, String> storedGenres = new LinkedHashMap<>();

    /** Every rejection reported. */
    private final List<Rejection> reported = new ArrayList<>();

    /** The declaration. */
    private final EnrichmentDefinition declared;

    /** Ids whose store fails. */
    private final Set<String> failing;

    /** The rows whose value an owner removed by hand. */
    private final Set<String> reverted = new LinkedHashSet<>();

    /** Whether the source offers reprocessing. */
    private boolean reprocessable = true;

    FakeSource(final EnrichmentDefinition definition, final Set<String> failingStores) {

        this.declared = definition;
        this.failing = failingStores;
    }

    FakeSource(final EnrichmentDefinition definition) {

        this(definition, Set.of());
    }

    FakeSource row(final String id, final String title) {

        titles.put(id, title);
        return this;
    }

    FakeSource revertedByHand(final String id) {

        reverted.add(id);
        return this;
    }

    FakeSource withoutReprocessing() {

        reprocessable = false;
        return this;
    }

    FakeContext control() {

        return contextStep;
    }

    FakeSource storedAlready(final String id, final String genre) {

        storedGenres.put(id, genre);
        return this;
    }

    Map<String, String> stored() {

        return Map.copyOf(storedGenres);
    }

    List<Rejection> rejections() {

        return List.copyOf(reported);
    }

    @Override
    public EnrichmentDefinition definition() {

        return declared;
    }

    @Override
    public Class<Answer> answerType() {

        return Answer.class;
    }

    @Override
    public Flow.Publisher<String> pending(final int limit) {

        return ReactorFlow.toFlow(Flux.fromIterable(titles.keySet()).filter(this::open).take(limit));
    }

    @Override
    public Flow.Publisher<String> stillPending(final List<String> ids) {

        return ReactorFlow.toFlow(Flux.fromIterable(ids).filter(titles::containsKey).filter(this::open));
    }

    @Override
    public Flow.Publisher<String> existing(final List<String> ids) {

        return ReactorFlow.toFlow(Flux.fromIterable(ids).filter(titles::containsKey));
    }

    @Override
    public Optional<Reprocessing<String>> reprocessing() {

        if (!reprocessable) {

            return Optional.empty();
        }
        return Optional.of(new FakeReprocessing(titles.keySet(), reverted));
    }

    @Override
    public String idOf(final String row) {

        return row;
    }

    @Override
    public Map<String, String> fields(final String row) {

        return Map.of(TITLE, titles.getOrDefault(row, contextStep.titleOf(row)));
    }

    @Override
    public Flow.Publisher<Vocabulary> context(final List<String> rows) {

        return contextStep.read();
    }

    @Override
    public List<String> contextRows(final Vocabulary context) {

        return contextStep.referenceIds();
    }

    @Override
    public String instructions(final Vocabulary context) {

        return "Pick a genre from: " + String.join(", ", context.genres().stream().sorted().toList());
    }

    @Override
    public List<EnrichedItem<String>> items(final Answer answer) {

        return answer.tags().stream().map(tag -> new EnrichedItem<>(tag.id(), tag.genre())).toList();
    }

    @Override
    public Optional<String> invalid(final Vocabulary context, final String row, final String value) {

        if (context.genres().contains(value)) {

            return Optional.empty();
        }
        return Optional.of("not in the vocabulary");
    }

    @Override
    public Flow.Publisher<Void> store(
        final Vocabulary context, final String row, final String value, final EnrichmentStamp stamp) {

        if (failing.contains(row)) {

            return ReactorFlow.toFlow(Mono.error(new IllegalStateException("disk full")));
        }
        storedGenres.put(row, value);
        return ReactorFlow.toFlow(Mono.empty());
    }

    @Override
    public Flow.Publisher<Void> rejected(final List<Rejection> rejected) {

        reported.addAll(rejected);
        return ReactorFlow.toFlow(Mono.empty());
    }

    private boolean open(final String id) {

        return !storedGenres.containsKey(id) && reported.stream().noneMatch(rejection -> rejection.id().equals(id));
    }
}
