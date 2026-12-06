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
import java.util.Queue;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import org.springframework.stereotype.Component;

/**
 * The tracks of the enrichment example and the genres the engine stored for them.
 *
 * <p>
 * It stands for the application's own table: a real application keeps the genre in a column or a side table and reads
 * the rows that lack it with a query. Each track also has an {@code owner} that the model is never shown, because
 * {@link GenreSource} does not declare it.
 * </p>
 *
 * {@snippet :
 *
 * tracks.add("t1", "Jazz at night", "someone@example.com");
 * Optional<String> genre = tracks.genreOf("t1");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
class GenreTracks {

    /** The genres every library starts with. */
    private static final Set<String> SEED = Set.of("jazz", "rock", "classical");

    /** The tracks, in insertion order. */
    private final Queue<GenreTrack> tracks = new ConcurrentLinkedQueue<>();

    /** The genres by track id. */
    private final Map<String, String> genres = new ConcurrentHashMap<>();

    /** The reasons the source rejected a track, by track id. */
    private final Map<String, String> rejected = new ConcurrentHashMap<>();

    void add(final String id, final String title, final String owner) {

        tracks.add(new GenreTrack(id, title, owner));
    }

    void clear() {

        tracks.clear();
        genres.clear();
        rejected.clear();
    }

    Optional<String> genreOf(final String id) {

        return Optional.ofNullable(genres.get(id));
    }

    int stored() {

        return genres.size();
    }

    Map<String, String> rejections() {

        return Map.copyOf(rejected);
    }

    List<GenreTrack> pending(final int limit) {

        return tracks.stream()
            .filter(track -> !genres.containsKey(track.id()) && !rejected.containsKey(track.id()))
            .limit(limit)
            .toList();
    }

    List<GenreTrack> pendingAmong(final List<String> ids) {

        return pending(Integer.MAX_VALUE).stream().filter(track -> ids.contains(track.id())).toList();
    }

    List<String> existingAmong(final List<String> ids) {

        return tracks.stream().map(GenreTrack::id).filter(ids::contains).toList();
    }

    Set<String> vocabulary() {

        final Set<String> all = new TreeSet<>(SEED);

        all.addAll(genres.values());
        return all;
    }

    List<GenreTrack> enriched(final int limit) {

        return tracks.stream().filter(track -> genres.containsKey(track.id())).limit(limit).toList();
    }

    void store(final String id, final String genre) {

        genres.put(id, genre);
    }

    void reject(final String id, final String reason) {

        rejected.put(id, reason);
    }
}
