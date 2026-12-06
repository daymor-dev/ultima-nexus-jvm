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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Flow;

import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichedItem;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentDefinition;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentSource;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentStamp;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.Rejection;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Declares the genre of a {@link Tune} as a value the engine fills, on the tune table itself.
 *
 * <p>
 * The rows that lack a genre are read from the generated {@code tune} table and the genre is written back by
 * {@link TuneGenres}, outside the generated service, so storing it publishes no event and cannot trigger itself; a
 * tune the model could not answer is recorded in the application's {@code tune_genre_rejection} table so the sweep
 * leaves it alone. {@link TuneGenreTrigger} enqueues a tune as soon as it is saved.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/admin/enrichment/tune-genres/enqueue {"ids":["123e4567-e89b-12d3-a456-426614174000"]} (role ADMIN)
 * // -> 200 {"name":"tune-genres","reason":"QUEUED","batches":1,"queued":1,"skipped":0,"deferred":0,"resumeAt":null}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
class TuneGenreSource implements EnrichmentSource<TuneRow, GenreVocabulary, GenreAnswer, String> {

    /** The source name used by the trigger and the operator routes. */
    static final String NAME = "tune-genres";

    /** The one field the model may see. */
    private static final String TITLE = "title";

    /** The tunes per prompt. */
    private static final int BATCH_SIZE = 10;

    /** The batches one sweep may queue. */
    private static final int BATCHES_PER_RUN = 5;

    /** The genres the application accepts. */
    private static final Set<String> GENRES = Set.of("jazz", "rock", "classical");

    /** The tunes and their genres. */
    private final TuneGenres tunes;

    /**
     * Creates the source.
     *
     * @param tuneGenres the tunes and their genres.
     */
    TuneGenreSource(final TuneGenres tuneGenres) {

        this.tunes = tuneGenres;
    }

    @Override
    public EnrichmentDefinition definition() {

        return EnrichmentDefinition.of(NAME, 1)
            .withFields(TITLE)
            .withBatchSize(BATCH_SIZE)
            .withMaxBatchesPerRun(BATCHES_PER_RUN);
    }

    @Override
    public Class<GenreAnswer> answerType() {

        return GenreAnswer.class;
    }

    @Override
    public Flow.Publisher<TuneRow> pending(final int limit) {

        return ReactorFlow.toFlow(tunes.pending(limit));
    }

    @Override
    public Flow.Publisher<TuneRow> stillPending(final List<String> ids) {

        return ReactorFlow.toFlow(tunes.pendingAmong(ids));
    }

    @Override
    public Flow.Publisher<String> existing(final List<String> ids) {

        return ReactorFlow.toFlow(tunes.existingAmong(ids));
    }

    @Override
    public String idOf(final TuneRow row) {

        return row.id();
    }

    @Override
    public Map<String, String> fields(final TuneRow row) {

        return Map.of(TITLE, row.title());
    }

    @Override
    public Flow.Publisher<GenreVocabulary> context(final List<TuneRow> rows) {

        return ReactorFlow.toFlow(Mono.just(new GenreVocabulary(GENRES)));
    }

    @Override
    public List<TuneRow> contextRows(final GenreVocabulary context) {

        return List.of();
    }

    @Override
    public String instructions(final GenreVocabulary context) {

        return "Give each tune one genre from: " + String.join(", ", context.genres()) + ".";
    }

    @Override
    public List<EnrichedItem<String>> items(final GenreAnswer answer) {

        return answer.tracks().stream().map(tune -> new EnrichedItem<>(tune.id(), tune.genre())).toList();
    }

    @Override
    public Optional<String> invalid(final GenreVocabulary context, final TuneRow row, final String value) {

        if (context.genres().contains(value)) {

            return Optional.empty();
        }
        return Optional.of("not in the vocabulary");
    }

    @Override
    public Flow.Publisher<Void> store(
        final GenreVocabulary context, final TuneRow row, final String value, final EnrichmentStamp stamp) {

        return ReactorFlow.toFlow(tunes.store(row.id(), value));
    }

    @Override
    public Flow.Publisher<Void> rejected(final List<Rejection> rejections) {

        return ReactorFlow.toFlow(Flux.fromIterable(rejections)
            .concatMap(rejection -> tunes.reject(rejection.id(), rejection.reason().name()))
            .then());
    }
}
