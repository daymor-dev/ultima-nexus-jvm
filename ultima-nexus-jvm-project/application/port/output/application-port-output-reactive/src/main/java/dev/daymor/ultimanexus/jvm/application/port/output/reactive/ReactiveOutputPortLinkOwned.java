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

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive output port of a link whose target type declares row ownership.
 *
 * <p>
 * Listing a track's tags returns tag rows, and linking a tag to a track changes how
 * that tag is used, so both act on the target's rows from the other side of the
 * association. Where the target is owned, they are narrowed exactly as its own
 * endpoints narrow them: this port reports whether the target a link names is
 * within a scope, so the service can refuse a link to a row the caller may not
 * change — as absent, not forbidden, which confirms nothing about another
 * subject's rows.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Boolean> mine = trackTagOutputPort.targetInScope(scope.writable(), new TrackTagId(trackId, tagId));
 * }
 *
 * @param  <O> The owning-side aggregate root.
 * @param  <T> The owned target-side aggregate root.
 * @param  <J> The join entity.
 * @param  <K> The join entity's composite key.
 * @author     Malcolm Rozé
 * @see        ReactiveOutputPortLink
 * @since      0.9.0
 */
public interface ReactiveOutputPortLinkOwned<O extends Identifiable<?>, T extends Identifiable<?>,
    J extends Identifiable<K>, K extends Comparable<? super K> & Serializable>
    extends ReactiveOutputPortLink<O, T, J, K> {

    /**
     * Reports whether the target the key names is within the scope.
     *
     * @param  scope The rows the caller may reach.
     * @param  key   The link's composite key, naming the target.
     * @return       A publisher emitting the single answer.
     */
    Flow.Publisher<Boolean> targetInScope(OwnershipScope scope, K key);
}
