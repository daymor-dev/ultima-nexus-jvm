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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.io.Serializable;
import java.util.function.Predicate;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionSnapshot;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The conditional-request seam the reactive by-id writes share: the freshness coordinates of a loaded row and the
 * check of a caller's precondition against them.
 *
 * <p>
 * The reactive load already holds the row, so the validators ({@code @Version}, the audit timestamp) are read off it
 * rather than through a second query. An entity with neither inherits the default, which reports
 * {@link VersionSnapshot#EMPTY} and therefore only satisfies a trivial precondition. Both the PATCH and the PUT
 * services evaluate {@code If-Match} / {@code If-Unmodified-Since} (RFC 9110 section 13.1) through this one seam, so
 * the two writes cannot disagree about when a request is stale.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Item> checked = service.guardPrecondition(loaded, snapshot -> snapshot.version() == 3L);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveServiceVersionSnapshot<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>> {

    /**
     * Returns the model class, which names the entity when a precondition fails.
     *
     * @return The model class.
     */
    Class<M> getModelClass();

    /**
     * Reads the conditional-request validators off the loaded model.
     *
     * <p>
     * Returns {@link VersionSnapshot#EMPTY} by default. Entities that carry a version or an audit timestamp override
     * this to expose them.
     * </p>
     *
     * {@snippet :
     *
     * @Override
     * public VersionSnapshot versionSnapshotOf(Item model) {
     *
     *     return new VersionSnapshot(model.getVersion(), model.getLastModifiedAt());
     * }
     * }
     *
     * @param  model The loaded target.
     * @return       Its freshness coordinates.
     */
    default VersionSnapshot versionSnapshotOf(final M model) {

        return VersionSnapshot.EMPTY;
    }

    /**
     * Checks a caller's precondition against the loaded row.
     *
     * @param  target       The loaded row.
     * @param  precondition The post-load guard.
     * @return              A {@link Mono} emitting the row, or a {@link PreconditionFailedException} signal when the
     *                      precondition rejects its snapshot.
     */
    default Mono<M> guardPrecondition(final M target, final Predicate<VersionSnapshot> precondition) {

        if (precondition.test(versionSnapshotOf(target))) {

            return Mono.just(target);
        }
        return Mono.error(new PreconditionFailedException("Conditional-request precondition failed for entity "
            + getModelClass().getSimpleName()
            + " with id "
            + target.getId()));
    }
}
