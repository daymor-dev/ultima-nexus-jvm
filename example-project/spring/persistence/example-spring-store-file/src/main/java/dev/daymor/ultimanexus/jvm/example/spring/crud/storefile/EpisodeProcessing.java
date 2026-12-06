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

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.file.AttachmentRemoved;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivationLifecycle;
import dev.daymor.ultimanexus.jvm.application.contract.file.DerivedFilesStored;

/**
 * Keeps the processing state of each episode from the events its background derivation announces.
 *
 * <p>
 * This is how an application maps the framework's events to a state machine of its own: {@code STARTED} is
 * {@code CONVERTING}, {@code RETRYING} keeps it converting and notes the attempt, {@code FAILED} is {@code FAILED}
 * with the sanitised reason, and the {@link DerivedFilesStored} the job announces on success is {@code READY}. The
 * events are delivered at least once, so every transition here is idempotent: it sets a state, it does not count.
 * When the episode's audio is removed, the {@link AttachmentRemoved} the generated detach announces forgets the
 * state, because there is nothing left to process.
 * A real application would write the state to a column of the record; here it is kept in memory, with the order the
 * transitions arrived in, which is enough to show the events arriving.
 * </p>
 *
 * {@snippet :
 *
 * Optional<String> state = processing.stateOf(episodeId);
 * }
 *
 * @author Malcolm Rozé
 * @see    EpisodeStreams
 * @since  0.9.0
 */
@Component
public class EpisodeProcessing {

    /** The state while an attempt runs, or between attempts. */
    public static final String CONVERTING = "CONVERTING";

    /** The state once the renditions are stored. */
    public static final String READY = "READY";

    /** The state once the job was given up. */
    public static final String FAILED = "FAILED";

    /** The current state of each episode. */
    private final Map<UUID, String> states = new ConcurrentHashMap<>();

    /** The states each episode went through, in order of arrival. */
    private final Map<UUID, List<String>> history = new ConcurrentHashMap<>();

    /** Why each failed episode failed. */
    private final Map<UUID, String> reasons = new ConcurrentHashMap<>();

    /**
     * Follows the start, the retries and the giving up of an episode's derivation.
     *
     * @param event what happened to the job.
     */
    @EventListener(condition = "#event.isOf('Episode', 'stream')")
    void onLifecycle(final DerivationLifecycle event) {

        final UUID episode = (UUID) event.ownerId();

        if (event.phase() == DerivationLifecycle.Phase.FAILED) {

            move(episode, FAILED);
            reasons.put(episode, Objects.requireNonNullElse(event.reason(), ""));
        } else {

            move(episode, CONVERTING);
        }
    }

    /**
     * Follows the success of an episode's derivation.
     *
     * @param derived the renditions the job stored.
     */
    @EventListener(condition = "#derived.isOf('Episode', 'stream')")
    void onStored(final DerivedFilesStored derived) {

        move((UUID) derived.ownerId(), READY);
    }

    /**
     * Forgets the processing of an episode whose audio was removed.
     *
     * @param removed the removed audio file.
     */
    @EventListener(condition = "#removed.isOf('Episode', 'audio')")
    void onAudioRemoved(final AttachmentRemoved removed) {

        final UUID episode = (UUID) removed.ownerId();
        states.remove(episode);
        reasons.remove(episode);
    }

    /**
     * The state of an episode.
     *
     * @param  episode the episode's identifier.
     * @return         its state, or empty when its derivation announced nothing.
     */
    public Optional<String> stateOf(final UUID episode) {

        return Optional.ofNullable(states.get(episode));
    }

    /**
     * The states an episode went through, in order of arrival.
     *
     * @param  episode the episode's identifier.
     * @return         the states, empty when nothing was announced.
     */
    public List<String> historyOf(final UUID episode) {

        return List.copyOf(history.getOrDefault(episode, List.of()));
    }

    /**
     * Why an episode's derivation was given up.
     *
     * @param  episode the episode's identifier.
     * @return         the sanitised reason, or empty when it was not given up.
     */
    public Optional<String> failureOf(final UUID episode) {

        return Optional.ofNullable(reasons.get(episode));
    }

    private void move(final UUID episode, final String state) {

        states.put(episode, state);
        history.computeIfAbsent(episode, key -> new CopyOnWriteArrayList<>()).add(state);
    }
}
