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

package dev.daymor.ultimanexus.jvm.example.spring.crud.storefile;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.file.AudioMetadata;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFilesStored;

/**
 * Keeps the playing time the audio renderer found while it encoded an episode's renditions.
 *
 * <p>
 * The renderer reports {@link AudioMetadata#DURATION_SECONDS} on each rendition it returns, and the generated
 * derivation job announces the stored renditions with it in a {@link DerivedFilesStored} event once they are
 * recorded and still current. This listener is the application's side of that: a real application would write the
 * value to a column of the record; here it is kept in memory, which is enough to show the value arriving. An event
 * is announced again when a job is retried, so recording a value twice is harmless.
 * </p>
 *
 * {@snippet :
 *
 * Optional<Double> seconds = durations.of(episodeId);
 * }
 *
 * @author Malcolm Rozé
 * @see    EpisodeStreams
 * @since  0.9.0
 */
@Component
public class EpisodeDurations {

    /** The playing time of each episode whose renditions were stored, in seconds. */
    private final Map<UUID, Double> seconds = new ConcurrentHashMap<>();

    /**
     * Records the playing time reported with an episode's stored renditions.
     *
     * @param derived the renditions the job stored.
     */
    @EventListener(condition = "#derived.isOf('Episode', 'stream')")
    void onStored(final DerivedFilesStored derived) {

        derived.metadata(AudioMetadata.DURATION_SECONDS.key())
            .map(Double::valueOf)
            .ifPresent(playing -> seconds.put((UUID) derived.ownerId(), playing));
    }

    /**
     * The playing time recorded for an episode.
     *
     * @param  episode the episode's identifier.
     * @return         its playing time in seconds, or empty when no rendition of it was stored.
     */
    public Optional<Double> of(final UUID episode) {

        return Optional.ofNullable(seconds.get(episode));
    }
}
