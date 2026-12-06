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

package dev.daymor.ultimanexus.jvm.application.contract.link;

import java.util.Objects;

/**
 * One link or unlink a generated link service is about to perform, as a
 * {@link LinkGuard} or {@link ReactiveLinkGuard} sees it.
 *
 * <p>
 * Both kinds carry the join key, which names both ends of the relationship —
 * for a composite key such as {@code TrackTagId(trackId, tagId)}, the owner and
 * the target. Sealed, so a guard can switch over it exhaustively.
 * </p>
 *
 * {@snippet :
 *
 * if (attempt instanceof LinkAttempt.Link(TrackTagId key)) {
 *
 *     refuseShadowedTag(key.trackId(), key.tagId());
 * }
 * }
 *
 * @param  <K> the join key type.
 * @author     Malcolm Rozé
 * @see        LinkGuard
 * @see        ReactiveLinkGuard
 * @since      0.9.0
 */
public sealed interface LinkAttempt<K> {

    /**
     * Returns the join key both kinds carry.
     *
     * @return the key naming the owner and the target.
     */
    K key();

    /**
     * A link about to be created.
     *
     * @param  <K> the join key type.
     * @param  key the key of the link.
     * @author     Malcolm Rozé
     * @since      0.9.0
     */
    record Link<K>(K key) implements LinkAttempt<K> {

        /**
         * Canonical constructor rejecting a {@code null} key.
         *
         * @param key the key of the link.
         */
        public Link {

            Objects.requireNonNull(key);
        }
    }

    /**
     * A link about to be removed.
     *
     * @param  <K> the join key type.
     * @param  key the key of the link.
     * @author     Malcolm Rozé
     * @since      0.9.0
     */
    record Unlink<K>(K key) implements LinkAttempt<K> {

        /**
         * Canonical constructor rejecting a {@code null} key.
         *
         * @param key the key of the link.
         */
        public Unlink {

            Objects.requireNonNull(key);
        }
    }
}
