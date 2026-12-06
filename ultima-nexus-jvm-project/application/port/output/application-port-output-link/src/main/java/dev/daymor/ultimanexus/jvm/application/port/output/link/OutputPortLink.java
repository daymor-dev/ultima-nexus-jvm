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

package dev.daymor.ultimanexus.jvm.application.port.output.link;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output port for persisting and removing a link between an
 * owner entity {@code O} and a target entity {@code T} through
 * a join entity {@code J} keyed by a composite key {@code K}.
 *
 * <p>
 * {@code OutputPortLink} is the outbound contract that the
 * application layer uses to mutate the join table backing a
 * many-to-many relationship. Infrastructure adapters (typically
 * Spring Data join repositories) implement this interface,
 * mapping the calls to the underlying persistence mechanism. The
 * contract is intentionally write-only at this layer — the
 * read-side counterparts (find-linked, count-by-owner,
 * exists-by-owner) live with their respective find / count /
 * exists ports in this same hexagonal architecture.
 * </p>
 *
 * {@snippet :
 * @Repository
 * public interface CompanyTagRepository
 *     extends JpaRepository<CompanyTagEntity, CompanyTagId>,
 *     OutputPortLink<CompanyEntity, TagEntity, CompanyTagEntity, CompanyTagId> {
 *
 *     // Default save / delete-by-id / exists-by-id come from JpaRepository.
 *     @Override
 *     default CompanyTagEntity saveLink(CompanyTagEntity joinEntity) {
 *
 *         return save(joinEntity);
 *     }
 * }
 * }
 *
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <J> The join entity type, identifiable by {@code K}.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface OutputPortLink<O extends Identifiable<?>, T extends Identifiable<?>, J extends Identifiable<K>,
    K extends Comparable<? super K> & Serializable> {

    /**
     * Persists the given join entity. Implementations are
     * expected to upsert — if the join entity already exists the
     * operation is a no-op.
     *
     * @param  joinEntity The join entity to persist; never
     *                    {@code null}.
     * @return            The persisted join entity; never
     *                    {@code null}.
     */
    J saveLink(J joinEntity);

    /**
     * Removes the join entity identified by {@code key}.
     * Idempotent — a call on an absent link is a no-op.
     *
     * @param key The composite key identifying the link to
     *            remove; never {@code null}.
     */
    void deleteLinkById(K key);

    /**
     * Returns whether a join entity identified by {@code key}
     * exists.
     *
     * @param  key The composite key to test; never {@code null}.
     * @return     {@code true} when a join entity with the given
     *             key is present.
     */
    boolean existsLinkById(K key);
}
