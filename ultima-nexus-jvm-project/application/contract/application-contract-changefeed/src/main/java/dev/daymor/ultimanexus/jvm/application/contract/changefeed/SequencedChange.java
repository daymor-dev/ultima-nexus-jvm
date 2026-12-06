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

import java.util.Objects;

import org.jspecify.annotations.Nullable;

/**
 * One item of a resumable change feed: a {@link ChangeEvent} with the
 * sequence number the feed assigned it, or the signal that the subscriber
 * must resynchronise.
 *
 * <p>
 * Sequence numbers increase strictly with every committed change the feed
 * publishes, across all entity types and tenants, so a subscriber sees a
 * subset of them in increasing order and may resume from the last one it
 * received. A {@linkplain #resync(long) resync} item carries no change: it
 * tells the subscriber that the position it asked to resume from is no
 * longer replayable (older than the feed's replay buffer, or from a
 * previous run of the server), so it must reload the entity state itself.
 * The item's {@code sequence} is then the feed's current head, the position
 * the live changes that follow continue from.
 * </p>
 *
 * {@snippet :
 *
 * SequencedChange change = SequencedChange.of(42, changeEvent);
 *
 * SequencedChange reload = SequencedChange.resync(310);
 * }
 *
 * @param  sequence the feed position of the change, or the feed head for a
 *                  resync.
 * @param  event    the change, or {@code null} for a resync.
 * @param  resync   whether this item asks the subscriber to resynchronise.
 * @author          Malcolm Rozé
 * @see             SequencedChangeFeedPort
 * @since           0.9.0
 */
public record SequencedChange(long sequence, @Nullable ChangeEvent event, boolean resync) {

    /**
     * Creates the item carrying a change.
     *
     * @param  sequence the feed position of the change.
     * @param  event    the change, never {@code null}.
     * @return          the item.
     */
    public static SequencedChange of(final long sequence, final ChangeEvent event) {

        return new SequencedChange(sequence, Objects.requireNonNull(event, "event"), false);
    }

    /**
     * Creates the item asking the subscriber to resynchronise.
     *
     * @param  head the feed's current head, from which live changes continue.
     * @return      the resync item.
     */
    public static SequencedChange resync(final long head) {

        return new SequencedChange(head, null, true);
    }
}
