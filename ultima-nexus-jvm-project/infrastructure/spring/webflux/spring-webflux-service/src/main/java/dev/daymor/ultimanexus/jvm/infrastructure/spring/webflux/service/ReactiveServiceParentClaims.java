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

import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.port.output.reactive.ReactiveOutputPortWritableParent;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Decides whether a row of an entity owned through a parent may be written.
 *
 * <p>
 * Such a row has no owner of its own: it is the caller's to change exactly when
 * its parent is. A create, replacement or patch names its parent in the body, so
 * the parent the row would hang off is asked of the persistence adapter — never
 * taken from what the body claims about it. A parent the caller may not write
 * and a parent that does not exist are refused identically with a not-found, so
 * the refusal confirms nothing about another subject's parent. A row naming no
 * parent at all would be owned by nobody and is refused with
 * {@link RowOwnershipViolationException}.
 * </p>
 *
 * {@snippet :
 *
 * return claiming(scope, model).flatMapMany(owned -> save(owned));
 * }
 *
 * @param  <M> The owned model type.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceOwnerClaims
 * @since      0.9.0
 */
public interface ReactiveServiceParentClaims<M> extends ReactiveServiceOwnedWrites<M> {

    @Override
    default Mono<M> claiming(final OwnershipScope scope, final M model) {

        final Object parentId = parentIdOf(model);

        if (parentId == null) {

            return Mono.error(new RowOwnershipViolationException(getModelName()));
        }

        return ReactorFlow.toMono(getReactiveOutputPortWritableParent().parentWritable(scope, parentId))
            .filter(Boolean::booleanValue)
            .switchIfEmpty(Mono.error(() -> new NotFoundException(getParentName(), parentId)))
            .thenReturn(model);
    }

    /**
     * The identifier of the parent the model names.
     *
     * @param  model the model.
     * @return       the parent's identifier, or {@code null} when it names none.
     */
    @Nullable
    Object parentIdOf(M model);

    /**
     * The port answering whether a parent is writable.
     *
     * @return the port; never {@code null}.
     */
    ReactiveOutputPortWritableParent getReactiveOutputPortWritableParent();

    /**
     * The parent entity name a refusal names.
     *
     * @return The parent's simple name.
     */
    String getParentName();
}
