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

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Contract for managing a link between two entities through a
 * join entity keyed by a composite identifier.
 *
 * <p>
 * {@code Linkable} is a write-side contract in the Ultima Nexus
 * hexagonal architecture. It is the application-layer capability
 * implemented by services and adapters that expose link / unlink
 * operations on a many-to-many association. Implementations are
 * expected to be idempotent: a {@code link(owner, target)} call
 * on an already-linked pair is a no-op, and an
 * {@code unlink(key)} on an absent link is a no-op.
 * </p>
 *
 * {@snippet :
 * public interface CompanyTagService extends Linkable<CompanyEntity, TagEntity, CompanyTagId> {
 *
 *     @Override
 *     void link(CompanyEntity owner, TagEntity target);
 *
 *     @Override
 *     void unlink(CompanyTagId key);
 *
 *     @Override
 *     boolean existsLink(CompanyTagId key);
 * }
 * }
 *
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface Linkable<O extends Identifiable<?>, T extends Identifiable<?>, K> {

    /**
     * Links the given owner to the given target. Idempotent — a
     * call on an already-linked pair is a no-op.
     *
     * @param owner  The owner entity; never {@code null}.
     * @param target The target entity; never {@code null}.
     */
    void link(O owner, T target);

    /**
     * Removes the link identified by {@code key}. Idempotent —
     * a call on an absent link is a no-op.
     *
     * @param key The composite key identifying the link to remove;
     *            never {@code null}.
     */
    void unlink(K key);

    /**
     * Returns whether a link identified by {@code key} exists.
     *
     * @param  key The composite key to test; never {@code null}.
     * @return     {@code true} when a link with the given key is
     *             present.
     */
    boolean existsLink(K key);
}
