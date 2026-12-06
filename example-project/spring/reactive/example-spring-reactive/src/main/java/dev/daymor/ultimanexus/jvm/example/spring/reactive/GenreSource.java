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
 * Declares the genre of a track as a value the engine fills in the background.
 *
 * <p>
 * Everything application-specific is here: which tracks lack a genre, that only the title may be sent to the model,
 * the genre vocabulary read for each batch (which instructs the model and checks its answer), the tracks already
 * enriched that are shown as reference but never touched, and where a valid genre is stored. Batching,
 * the quota, the job queue, retries and the run-now route are the framework's.
 * </p>
 *
 * {@snippet :
 *
 * // POST /api/admin/enrichment/track-genres/run (role ADMIN)
 * // -> 200 {"name":"track-genres","reason":"QUEUED","batches":2,"items":20,"resumeAt":null}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
class GenreSource implements EnrichmentSource<GenreTrack, GenreVocabulary, GenreAnswer, String> {

    /** The source name used by the run-now route. */
    static final String NAME = "track-genres";

    /** The one field the model may see. */
    private static final String TITLE = "title";

    /** The tracks per prompt. */
    private static final int BATCH_SIZE = 10;

    /** The batches one sweep may queue. */
    private static final int BATCHES_PER_RUN = 5;

    /** The tracks already enriched that the model sees as reference. */
    private static final int REFERENCE_TRACKS = 20;

    /** The tracks and their genres. */
    private final GenreTracks tracks;

    /**
     * Creates the source.
     *
     * @param genreTracks the tracks.
     */
    GenreSource(final GenreTracks genreTracks) {

        this.tracks = genreTracks;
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
    public Flow.Publisher<GenreTrack> pending(final int limit) {

        return ReactorFlow.toFlow(Flux.fromIterable(tracks.pending(limit)));
    }

    @Override
    public Flow.Publisher<GenreTrack> stillPending(final List<String> ids) {

        return ReactorFlow.toFlow(Flux.fromIterable(tracks.pendingAmong(ids)));
    }

    @Override
    public Flow.Publisher<String> existing(final List<String> ids) {

        return ReactorFlow.toFlow(Flux.fromIterable(tracks.existingAmong(ids)));
    }

    @Override
    public String idOf(final GenreTrack row) {

        return row.id();
    }

    @Override
    public Map<String, String> fields(final GenreTrack row) {

        return Map.of(TITLE, row.title());
    }

    @Override
    public Flow.Publisher<GenreVocabulary> context(final List<GenreTrack> rows) {

        return ReactorFlow.toFlow(Mono.fromSupplier(() -> new GenreVocabulary(tracks.vocabulary())));
    }

    @Override
    public List<GenreTrack> contextRows(final GenreVocabulary context) {

        return tracks.enriched(REFERENCE_TRACKS);
    }

    @Override
    public String instructions(final GenreVocabulary context) {

        return "Give each track one genre from: " + String.join(", ", context.genres()) + ".";
    }

    @Override
    public List<EnrichedItem<String>> items(final GenreAnswer answer) {

        return answer.tracks().stream().map(track -> new EnrichedItem<>(track.id(), track.genre())).toList();
    }

    @Override
    public Optional<String> invalid(final GenreVocabulary context, final GenreTrack row, final String value) {

        if (context.genres().contains(value)) {

            return Optional.empty();
        }
        return Optional.of("not in the vocabulary");
    }

    @Override
    public Flow.Publisher<Void> store(
        final GenreVocabulary context, final GenreTrack row, final String value, final EnrichmentStamp stamp) {

        return ReactorFlow.toFlow(Mono.fromRunnable(() -> tracks.store(row.id(), value)));
    }

    @Override
    public Flow.Publisher<Void> rejected(final List<Rejection> rejections) {

        return ReactorFlow.toFlow(Mono.fromRunnable(
            () -> rejections.forEach(rejection -> tracks.reject(rejection.id(), rejection.reason().name()))));
    }
}
