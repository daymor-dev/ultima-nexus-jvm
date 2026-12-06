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
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * The SQL of the genre enrichment over the generated {@code tune} table and the application's
 * {@code tune_genre_rejection} table.
 *
 * <p>
 * The genre is written with a plain update, not through the generated service, so storing it publishes no event and
 * cannot trigger the enrichment again. An identifier that is not the canonical text of a UUID names no tune.
 * </p>
 *
 * {@snippet :
 *
 * Flux<TuneRow> rows = tunes.pending(10);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
class TuneGenres {

    /** The column of the identifier, and the bind name of one identifier. */
    private static final String ID = "id";

    /** The column of the title. */
    private static final String TITLE = "title";

    /** The bind name of the identifiers. */
    private static final String IDS = "ids";

    /** The tunes that lack a genre and were not rejected. */
    private static final String LACKING_GENRE = "SELECT t.id, t.title FROM tune t WHERE t.genre IS NULL"
        + " AND NOT EXISTS (SELECT 1 FROM tune_genre_rejection r WHERE r.tune_id = t.id)";

    /** The application's R2DBC client. */
    private final DatabaseClient database;

    /**
     * Creates the queries.
     *
     * @param databaseClient the R2DBC client.
     */
    TuneGenres(final DatabaseClient databaseClient) {

        this.database = databaseClient;
    }

    Flux<TuneRow> pending(final int limit) {

        return database.sql(LACKING_GENRE + " ORDER BY t.id LIMIT :limit")
            .bind("limit", limit)
            .fetch()
            .all()
            .map(TuneGenres::rowOf);
    }

    Flux<TuneRow> pendingAmong(final List<String> ids) {

        return withUuids(ids,
            uuids -> database.sql(LACKING_GENRE + " AND t.id IN (:ids)")
                .bind(IDS, uuids)
                .fetch()
                .all()
                .map(TuneGenres::rowOf));
    }

    Flux<String> existingAmong(final List<String> ids) {

        return withUuids(ids,
            uuids -> database.sql("SELECT id FROM tune WHERE id IN (:ids)")
                .bind(IDS, uuids)
                .mapValue(UUID.class)
                .all()
                .map(UUID::toString));
    }

    Mono<Void> store(final String id, final String genre) {

        return database.sql("UPDATE tune SET genre = :genre WHERE id = :id")
            .bind("genre", genre)
            .bind(ID, UUID.fromString(id))
            .then();
    }

    Mono<Void> reject(final String id, final String reason) {

        return database
            .sql("INSERT INTO tune_genre_rejection (tune_id, reason) VALUES (:id, :reason)"
                + " ON CONFLICT (tune_id) DO UPDATE SET reason = EXCLUDED.reason")
            .bind(ID, UUID.fromString(id))
            .bind("reason", reason)
            .then();
    }

    private static <T> Flux<T> withUuids(final List<String> ids, final Function<List<UUID>, Flux<T>> query) {

        final List<UUID> uuids = ids.stream().map(TuneGenres::uuidOf).flatMap(Optional::stream).toList();

        if (uuids.isEmpty()) {

            return Flux.empty();
        }
        return query.apply(uuids);
    }

    private static TuneRow rowOf(final Map<String, Object> row) {

        return new TuneRow(Objects.requireNonNull(row.get(ID), ID).toString(),
            Objects.requireNonNull(row.get(TITLE), TITLE).toString());
    }

    private static Optional<UUID> uuidOf(final String id) {

        try {

            // Only the canonical text names a tune, so the identifiers read back match the ones asked for.
            return Optional.of(UUID.fromString(id)).filter(parsed -> parsed.toString().equals(id));
        } catch (final IllegalArgumentException malformed) {

            return Optional.empty();
        }
    }
}
