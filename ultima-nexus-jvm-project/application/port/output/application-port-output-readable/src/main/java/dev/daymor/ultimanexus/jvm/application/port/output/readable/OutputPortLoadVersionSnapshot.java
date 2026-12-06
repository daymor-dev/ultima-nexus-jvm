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

package dev.daymor.ultimanexus.jvm.application.port.output.readable;

import java.io.Serializable;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;

/**
 * Output port for loading the freshness coordinates of a persisted
 * resource — its optimistic-lock version and last-modified
 * timestamp — without retrieving the full model.
 *
 * <p>
 * {@code OutputPortLoadVersionSnapshot} is the persistence-side
 * source for RFC 7232 / RFC 9110 conditional-request evaluation. The
 * version and last-modified timestamp live on the persistence entity
 * (its {@code @Version} and {@code @LastModifiedDate} columns); the
 * application-layer domain type deliberately omits them. This port
 * lets the conditional-request machinery compare an inbound
 * precondition against the stored resource by reading just the two
 * validators at the persistence boundary, so the domain type never
 * has to expose them. Implementations read the entity (NONE-mode
 * repositories, where the model is the entity) or read the entity
 * before mapping it to the domain (the generated persistence adapter
 * in a split DTO topology).
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public Optional<VersionSnapshot> loadVersionSnapshot(UUID id) {
 *
 *     return repository.findById(id)
 *         .map(entity -> new VersionSnapshot(entity.getVersion(), entity.getLastModifiedAt()));
 * }
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @author     Malcolm Rozé
 * @see        VersionSnapshot
 * @since      0.9.0
 */
public interface OutputPortLoadVersionSnapshot<I extends Comparable<? super I> & Serializable> {

    /**
     * Loads the freshness coordinates of the resource with the
     * given identifier.
     *
     * @param  id The ID of the resource.
     * @return    An {@link Optional} carrying the resource's
     *            {@link VersionSnapshot} when it exists, or empty
     *            when no resource has the given ID.
     */
    Optional<VersionSnapshot> loadVersionSnapshot(I id);
}
