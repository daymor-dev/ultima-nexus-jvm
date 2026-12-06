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
import java.util.concurrent.Flow;
import java.util.function.Supplier;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.link.LinkAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortLink;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortLinkOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Reactive Spring service linking an aggregate root to an owned target, within the
 * caller's scope over that target.
 *
 * <p>
 * Linking a tag to a track changes how that tag is used, so it takes the right to
 * change the tag: the caller's own, or a shared one when they may curate the shared
 * set. Reading a link needs only the right to read the tag. A target outside those
 * scopes is refused as absent — the same {@code 404} an unknown id answers — so a
 * probe cannot learn that somebody else's row exists.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<TrackTagEntity> linked = trackTagService.link(scope, track, tag); // 404 for another's tag
 * }
 *
 * @param  <O> The owning-side aggregate root.
 * @param  <T> The owned target-side aggregate root.
 * @param  <J> The join entity.
 * @param  <K> The join entity's composite key.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceLink
 * @since      0.9.0
 */
public interface ReactiveServiceLinkOwned<O extends Identifiable<?>, T extends Identifiable<?>,
    J extends Identifiable<K>, K extends Comparable<? super K> & Serializable> extends ReactiveServiceLink<O, T, J, K> {

    /**
     * Returns the link's output port, which also answers whether a target is in scope.
     *
     * @return The output port.
     */
    ReactiveOutputPortLinkOwned<O, T, J, K> getReactiveOutputPortLinkOwned();

    /**
     * The target entity's name, which a refusal names.
     *
     * @return The target's simple name.
     */
    String getTargetName();

    @Override
    default ReactiveOutputPortLink<O, T, J, K> getReactiveOutputPortLink() {

        return getReactiveOutputPortLinkOwned();
    }

    @Override
    default Flow.Publisher<J> link(final OwnershipScope scope, final O owner, final T target) {

        final J join = getJoinFactory().create(owner, target);
        final K key = keyOf(join);

        return transactional(whenInScope(scope.writable(), key,
            () -> guardedLink(new LinkAttempt.Link<>(key), () -> getReactiveOutputPortLinkOwned().saveLink(join))));
    }

    @Override
    default Flow.Publisher<Void> unlink(final OwnershipScope scope, final K key) {

        return transactional(whenInScope(scope.writable(), key, () -> guardedLink(new LinkAttempt.Unlink<>(key),
            () -> getReactiveOutputPortLinkOwned().deleteLinkById(key))));
    }

    @Override
    default Flow.Publisher<Boolean> existsLink(final OwnershipScope scope, final K key) {

        final Mono<Boolean> exists = ReactorFlow.toFlux(getReactiveOutputPortLinkOwned().targetInScope(scope, key))
            .next()
            .filter(Boolean::booleanValue)
            .flatMap(inScope -> ReactorFlow.toFlux(getReactiveOutputPortLinkOwned().existsLinkById(key)).next())
            .defaultIfEmpty(Boolean.FALSE);
        return ReactorFlow.toFlow(exists);
    }

    private <R> Flow.Publisher<R> whenInScope(
        final OwnershipScope scope, final K key, final Supplier<Flow.Publisher<R>> write) {

        final Mono<R> guarded = ReactorFlow.toFlux(getReactiveOutputPortLinkOwned().targetInScope(scope, key))
            .next()
            .filter(Boolean::booleanValue)
            .switchIfEmpty(Mono.error(() -> new NotFoundException(getTargetName(), key)))
            .flatMap(inScope -> Mono.from(ReactorFlow.toFlux(write.get())));
        return ReactorFlow.toFlow(guarded);
    }
}
