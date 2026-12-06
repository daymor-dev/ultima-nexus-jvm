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
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.link.LinkAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.link.ReactiveLinkGuard;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortLink;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive application service linking and unlinking two aggregate roots,
 * running the two mutating methods of {@link ReactiveInputPortLink} in a
 * transaction.
 *
 * <p>
 * The transaction is opened inside the returned chain through
 * {@link ReactiveServiceTransactional}, where the link's statements can join
 * it; the existence check reads without one, matching the blocking
 * {@code ServiceLink}. Both writes consult the relationship's
 * {@link ReactiveLinkGuard} beans first, on the same chain; a generated service
 * supplies them, a hand-written one inherits none.
 * </p>
 *
 * {@snippet :
 * @Service
 * public class TrackTagService implements ReactiveServiceLink<TrackEntity, TagEntity, TrackTagEntity, TrackTagId> {
 *
 *     private final TrackTagOutputPort outputPort;
 *
 *     @Override
 *     public ReactiveOutputPortLink<TrackEntity, TagEntity, TrackTagEntity, TrackTagId> getReactiveOutputPortLink() {
 *
 *         return outputPort;
 *     }
 *
 *     @Override
 *     public JoinFactory<TrackEntity, TagEntity, TrackTagEntity> getJoinFactory() {
 *
 *         return TrackTagEntity::new;
 *     }
 *
 *     @Override
 *     public ReactiveWriteTransaction getWriteTransaction() {
 *
 *         return writeTransaction;
 *     }
 * }
 * }
 *
 * @param  <O> The owner entity type.
 * @param  <T> The target entity type.
 * @param  <J> The join entity type, identifiable by {@code K}.
 * @param  <K> The composite-key type.
 * @author     Malcolm Rozé
 * @see        ReactiveInputPortLink
 * @since      0.9.0
 */
public interface ReactiveServiceLink<O extends Identifiable<?>, T extends Identifiable<?>, J extends Identifiable<K>,
    K extends Comparable<? super K> & Serializable>
    extends ReactiveInputPortLink<O, T, J, K>, ReactiveServiceTransactional {

    @Override
    default Flow.Publisher<J> link(final O owner, final T target) {

        final J join = getJoinFactory().create(owner, target);

        return transactional(
            guardedLink(new LinkAttempt.Link<>(keyOf(join)), () -> getReactiveOutputPortLink().saveLink(join)));
    }

    @Override
    default Flow.Publisher<Void> unlink(final K key) {

        return transactional(guardedLink(new LinkAttempt.Unlink<>(key), () -> ReactiveInputPortLink.super.unlink(key)));
    }

    /**
     * Returns the guards to consult, in the order they run.
     *
     * @return the guards; empty when the relationship declares none.
     */
    default List<ReactiveLinkGuard<K>> getReactiveLinkGuards() {

        return List.of();
    }

    /**
     * Returns the write, subscribed only after every guard allowed the attempt.
     *
     * @param  <R>     the write's element type.
     * @param  attempt the link or unlink about to be performed.
     * @param  write   supplies the write; invoked only once the guards allowed it.
     * @return         the guarded write.
     */
    default <R> Flow.Publisher<R> guardedLink(final LinkAttempt<K> attempt, final Supplier<Flow.Publisher<R>> write) {

        final List<ReactiveLinkGuard<K>> guards = getReactiveLinkGuards();

        if (guards.isEmpty()) {

            return write.get();
        }
        final Mono<Void> allowed
            = Flux.fromIterable(guards).concatMap(guard -> ReactorFlow.toMono(guard.check(attempt))).then();

        return ReactorFlow.toFlow(allowed.thenMany(Flux.defer(() -> ReactorFlow.toFlux(write.get()))));
    }

    /**
     * Returns the key of a join about to be stored.
     *
     * @param  join the join built from the owner and the target.
     * @return      its key, which names both ends.
     */
    default K keyOf(final J join) {

        return Objects.requireNonNull(join.getId(), "the join factory produced a join without a key");
    }
}
