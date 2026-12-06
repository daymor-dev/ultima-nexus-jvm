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

package dev.daymor.ultimanexus.jvm.application.port.output.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port writing the join table behind a many-to-many
 * association.
 *
 * <p>
 * This is the reactive peer of {@code OutputPortLink}. A join table joins
 * two aggregate roots and so belongs to neither, which is why the link is
 * its own port rather than part of either entity's persistence: the
 * adapter composes the three statements itself. Every method returns a
 * {@link Flow.Publisher} so the reactive stack never blocks a request
 * thread on the store, and so the application layer stays free of any
 * particular reactive library.
 * </p>
 *
 * {@snippet :
 * public class TrackTagOutputPort
 *     implements ReactiveOutputPortLink<TrackEntity, TagEntity, TrackTagEntity, TrackTagId> {
 *
 *     @Override
 *     public Flow.Publisher<TrackTagEntity> saveLink(TrackTagEntity joinEntity) {
 *
 *         return JdkFlowAdapter.publisherToFlowPublisher(insert(joinEntity));
 *     }
 * }
 * }
 *
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <J> The join entity type, identifiable by {@code K}.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @see        "ReactiveInputPortLink"
 * @since      0.9.0
 */
public interface ReactiveOutputPortLink<O extends Identifiable<?>, T extends Identifiable<?>, J extends Identifiable<K>,
    K extends Comparable<? super K> & Serializable> {

    /**
     * Persists the given join entity, upserting so a repeated link is a
     * no-op rather than a primary-key violation.
     *
     * @param  joinEntity The join entity to persist; never {@code null}.
     * @return            A publisher emitting the persisted join entity.
     */
    Flow.Publisher<J> saveLink(J joinEntity);

    /**
     * Removes the join entity identified by {@code key}, completing
     * empty when the link was already absent.
     *
     * @param  key The composite key of the link to remove.
     * @return     A publisher completing when the link is gone.
     */
    Flow.Publisher<Void> deleteLinkById(K key);

    /**
     * Reports whether the join entity identified by {@code key} exists.
     *
     * @param  key The composite key to probe.
     * @return     A publisher emitting the single answer.
     */
    Flow.Publisher<Boolean> existsLinkById(K key);
}
