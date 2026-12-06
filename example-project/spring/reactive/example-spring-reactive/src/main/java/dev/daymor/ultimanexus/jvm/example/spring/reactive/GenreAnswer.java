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

/**
 * The typed answer the model gives for a batch of tracks: one genre per track id.
 *
 * {@snippet :
 *
 * GenreAnswer answer = new GenreAnswer(List.of(new GenreAnswer.TrackGenre("t1", "jazz")));
 * }
 *
 * @param  tracks the genre per track.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
record GenreAnswer(List<TrackGenre> tracks) {

    /**
     * Copies the list.
     *
     * @param tracks the genre per track.
     */
    GenreAnswer {

        tracks = List.copyOf(tracks);
    }

    /**
     * One track's genre.
     *
     * @param id    the track id, as the batch showed it.
     * @param genre the genre the model chose.
     */
    record TrackGenre(String id, String genre) {}
}
