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

package dev.daymor.ultimanexus.jvm.infrastructure.r2dbc;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.Flow;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.security.ErasureOrder;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveOwnedDataErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.ReactiveOwnedEntityEraser;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Erases an owner's rows across every reactive {@code @OwnedBy} entity, one entity
 * after another in an order the foreign keys accept.
 *
 * <p>
 * Sequential on purpose: the entities share the caller's transaction, whose
 * connection runs one statement at a time, and a later entity's rows may reference
 * an earlier one's.
 * </p>
 *
 * {@snippet :
 *
 * Mono<Long> removed = ReactorFlow.toMono(new R2dbcOwnedDataErasure(erasers).eraseAll(accountId.toString()))
 *     .as(transaction::transactional);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class R2dbcOwnedDataErasure implements ReactiveOwnedDataErasure {

    /** The erasers in an order the foreign keys accept. */
    private final List<ReactiveOwnedEntityEraser> erasers;

    /**
     * Creates the erasure over every contributed eraser.
     *
     * @param contributed the generated erasers; must not be {@code null}.
     */
    public R2dbcOwnedDataErasure(final Iterable<ReactiveOwnedEntityEraser> contributed) {

        this.erasers = ErasureOrder.of(Objects.requireNonNull(contributed, "contributed"),
            ReactiveOwnedEntityEraser::entityName, ReactiveOwnedEntityEraser::precedes);
    }

    @Override
    public Flow.Publisher<Long> eraseAll(final Object owner) {

        Objects.requireNonNull(owner, "owner");

        return ReactorFlow.toFlow(Flux.fromIterable(erasers)
            .concatMap(eraser -> ReactorFlow.toMono(eraser.erase(owner)).defaultIfEmpty(0L))
            .reduce(0L, Long::sum)
            .switchIfEmpty(Mono.just(0L)));
    }

    @Override
    public List<String> entities() {

        return erasers.stream().map(ReactiveOwnedEntityEraser::entityName).toList();
    }
}
