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

package dev.daymor.ultimanexus.jvm.application.contract.changefeed;

import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

/**
 * A {@link ChangeFeedPort} whose subscribers can resume after a
 * disconnect.
 *
 * <p>
 * The feed keeps a bounded replay buffer of its latest changes. A
 * subscriber that reconnects names the sequence of the last change it
 * received; the feed replays what it missed, in order, then continues
 * live. When that position has fallen out of the buffer the feed first
 * emits a {@linkplain SequencedChange#resync(long) resync} item and then
 * continues live from its head, so a client never silently skips changes.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<SequencedChange> feed = port.subscribeSequenced(request, lastSeenSequence);
 * }
 *
 * @author Malcolm Rozé
 * @see    SequencedChange
 * @since  0.9.0
 */
public interface SequencedChangeFeedPort extends ChangeFeedPort {

    /**
     * Opens a feed that resumes after the given sequence.
     *
     * @param  request      the scope to follow.
     * @param  lastSequence the sequence of the last change the subscriber
     *                      received, or {@code null} for a fresh
     *                      subscription that wants live changes only.
     * @return              a publisher of the missed changes, then the live
     *                      ones, each with its sequence.
     */
    Flow.Publisher<SequencedChange> subscribeSequenced(ChangeFeedRequest request, @Nullable Long lastSequence);
}
