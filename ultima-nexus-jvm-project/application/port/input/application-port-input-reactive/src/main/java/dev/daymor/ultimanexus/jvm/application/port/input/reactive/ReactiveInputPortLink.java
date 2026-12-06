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

package dev.daymor.ultimanexus.jvm.application.port.input.reactive;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.link.JoinFactory;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port linking and unlinking two aggregate roots across a
 * join table.
 *
 * <p>
 * This is the reactive peer of {@code InputPortLink}, and keeps the same
 * contract: linking is idempotent, so re-linking an already-linked pair
 * succeeds instead of failing on the join table's primary key. The
 * idempotence is delegated to the output port, whose {@code saveLink}
 * upserts — expressing it as a read-then-write here would be a race
 * between two requests on the same pair.
 * </p>
 *
 * {@snippet :
 * public class TrackTagService implements ReactiveInputPortLink<TrackEntity, TagEntity, TrackTagEntity, TrackTagId> {
 *
 *     @Override
 *     public ReactiveOutputPortLink<TrackEntity, TagEntity, TrackTagEntity, TrackTagId> getReactiveOutputPortLink() {
 *
 *         return outputPort;
 *     }
 * }
 * }
 *
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <J> The join entity type, identifiable by {@code K}.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortLink
 * @since      0.9.0
 */
public interface ReactiveInputPortLink<O extends Identifiable<?>, T extends Identifiable<?>, J extends Identifiable<K>,
    K extends Comparable<? super K> & Serializable> {

    /**
     * Returns the reactive output port writing the join table.
     *
     * @return The reactive output port.
     */
    ReactiveOutputPortLink<O, T, J, K> getReactiveOutputPortLink();

    /**
     * Returns the factory building a join entity from the two sides.
     *
     * @return The join factory.
     */
    JoinFactory<O, T, J> getJoinFactory();

    /**
     * Links the owner to the target, idempotently.
     *
     * @param  owner  The owning aggregate root.
     * @param  target The target aggregate root.
     * @return        A publisher completing when the link is present.
     */
    default Flow.Publisher<J> link(final O owner, final T target) {

        return getReactiveOutputPortLink().saveLink(getJoinFactory().create(owner, target));
    }

    /**
     * Links the pair on behalf of a caller.
     *
     * <p>
     * The caller's scope decides nothing here: a link to a type that declares no
     * ownership is anyone's to make whom the role matrix admits. A link to an
     * owned type is a change to that row's use, and its service narrows it.
     * </p>
     *
     * @param  scope  The caller's resolved scope over the linked type.
     * @param  owner  The owning-side aggregate root.
     * @param  target The target-side aggregate root.
     * @return        A publisher emitting the persisted join entity.
     */
    default Flow.Publisher<J> link(final OwnershipScope scope, final O owner, final T target) {

        return link(owner, target);
    }

    /**
     * Removes the link identified by {@code key}, idempotently.
     *
     * @param  key The composite key of the link to remove.
     * @return     A publisher completing when the link is gone.
     */
    default Flow.Publisher<Void> unlink(final K key) {

        return getReactiveOutputPortLink().deleteLinkById(key);
    }

    /**
     * Unlinks the pair on behalf of a caller.
     *
     * @param  scope The caller's resolved scope over the linked type.
     * @param  key   The composite key of the link to remove.
     * @return       A publisher completing when the link is gone.
     * @see          #link(OwnershipScope, Identifiable, Identifiable)
     */
    default Flow.Publisher<Void> unlink(final OwnershipScope scope, final K key) {

        return unlink(key);
    }

    /**
     * Reports whether the link identified by {@code key} exists.
     *
     * @param  key The composite key to probe.
     * @return     A publisher emitting the single answer.
     */
    default Flow.Publisher<Boolean> existsLink(final K key) {

        return getReactiveOutputPortLink().existsLinkById(key);
    }

    /**
     * Reports whether the link exists, as a caller sees it.
     *
     * @param  scope The caller's resolved scope over the linked type.
     * @param  key   The composite key to probe.
     * @return       A publisher emitting the single answer.
     * @see          #link(OwnershipScope, Identifiable, Identifiable)
     */
    default Flow.Publisher<Boolean> existsLink(final OwnershipScope scope, final K key) {

        return existsLink(key);
    }
}
