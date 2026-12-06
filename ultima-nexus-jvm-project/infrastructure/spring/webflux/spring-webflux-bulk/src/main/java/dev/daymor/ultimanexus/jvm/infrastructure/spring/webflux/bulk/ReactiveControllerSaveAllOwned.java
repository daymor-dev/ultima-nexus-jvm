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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk;

import java.io.Serializable;

import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;
import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveAll;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveAllOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkRequestContext;

/**
 * The {@code SAVE_ALL} controller of an entity declaring row ownership.
 *
 * <p>
 * The same endpoint, with the caller's ownership scope resolved once at the web boundary and handed to the
 * scope-taking port, so every item is claimed for that caller exactly as a single create would claim it. A
 * request cannot file an item under another owner or leave it shared, and an item that tries is refused in its
 * own slot.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/notes")
 * public class NoteController
 *     implements ReactiveControllerSaveAllOwned<UUID, NoteRequest, Note, NoteResponse>, ReactiveOwnedController {
 *
 *     // accessors returning the service, the mappers and the BulkProperties + parsers + encoder ...
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <IN>  The input DTO type carried by the bulk request items.
 * @param  <M>   The {@link Identifiable} model type.
 * @param  <OUT> The response type each created item is reported as.
 * @author       Malcolm Rozé
 * @see          ReactiveControllerSaveAll
 * @since        0.9.0
 */
public interface ReactiveControllerSaveAllOwned<I extends Comparable<? super I> & Serializable, IN,
    M extends Identifiable<I>, OUT> extends ReactiveControllerSaveAll<I, IN, M, OUT> {

    /**
     * Returns the scope-taking input port that runs the bulk create.
     *
     * @return The reactive owned input port (never {@code null}).
     */
    ReactiveInputPortSaveAllOwned<I, M> getReactiveInputPortSaveAllOwned();

    @Override
    default ReactiveInputPortSaveAll<I, M> getReactiveInputPortSaveAll() {

        return getReactiveInputPortSaveAllOwned();
    }

    @Override
    default Mono<BulkResult<M>> createAll(final BulkRequest<M> models, final BulkRequestContext context) {

        return scoped(scope -> getReactiveInputPortSaveAllOwned().saveAll(scope, models, context.limits())).next();
    }
}
