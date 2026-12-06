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

import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Inbound link payload threaded through the adapter pipelines.
 *
 * <p>
 * {@code LinkRequest} carries the three values an idempotent
 * link operation needs: the owner entity, the target entity, and
 * the composite key derived from their identifiers. Adapters
 * construct it from path / query / body parameters before
 * delegating to a {@link Linkable} implementation.
 * </p>
 *
 * {@snippet :
 *
 * CompanyEntity owner = CompanyEntity.builder().id(ownerId).build();
 *
 * TagEntity target = TagEntity.builder().id(targetId).build();
 *
 * CompanyTagId key = new CompanyTagId(ownerId, targetId);
 *
 * LinkRequest<CompanyEntity, TagEntity, CompanyTagId> request = new LinkRequest<>(owner, target, key);
 * }
 *
 * @param  owner  The owner entity; never {@code null}.
 * @param  target The target entity; never {@code null}.
 * @param  key    The composite key identifying the link; never
 *                {@code null}.
 * @param  <O>    The owner entity type.
 * @param  <T>    The target entity type.
 * @param  <K>    The composite-key type.
 * @author        Malcolm Rozé
 * @see           Linkable
 * @since         0.9.0
 */
public record LinkRequest<O extends Identifiable<?>, T extends Identifiable<?>, K>(O owner, T target, K key) {

    /**
     * Canonical constructor performing null validation.
     */
    public LinkRequest {

        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(key, "key");
    }
}
