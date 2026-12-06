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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.rest;

import java.io.Serializable;
import java.util.function.Function;

import jakarta.validation.groups.Default;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive Spring WebFlux controller interface for saving a new entity.
 *
 * <p>
 * Implement this interface in a reactive {@code @RestController} to expose a
 * {@code POST} endpoint that maps the validated request body to a model
 * through {@link #saveRequestMapper()}, delegates to the reactive save input
 * port, maps the saved model through {@link #saveResponseMapper()}, and
 * emits {@code 201 Created} with the body.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class ItemController implements ReactiveControllerSave<UUID, ItemDto, Item, ItemDto> {
 *
 *     @Override
 *     public ReactiveInputPortSave<UUID, Item> getReactiveInputPortSave() {
 *
 *         return service;
 *     }
 *
 *     @Override
 *     public Function<ItemDto, Item> saveRequestMapper() {
 *
 *         return mapper::toModel;
 *     }
 *
 *     @Override
 *     public Function<Item, ItemDto> saveResponseMapper() {
 *
 *         return mapper::toDto;
 *     }
 * }
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <IN>  The request body type.
 * @param  <M>   The {@link Identifiable} model.
 * @param  <OUT> The response body type.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
public interface ReactiveControllerSave<I extends Comparable<? super I> & Serializable, IN, M extends Identifiable<I>,
    OUT> extends ReactiveRequestScope {

    /**
     * Returns the reactive input port for saving an entity.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortSave<I, M> getReactiveInputPortSave();

    /**
     * Returns the function mapping the request body to a model.
     *
     * @return The request-to-model mapping function.
     */
    Function<IN, M> saveRequestMapper();

    /**
     * Returns the function mapping the saved model to the response body.
     *
     * @return The model-to-response mapping function.
     */
    Function<M, OUT> saveResponseMapper();

    /**
     * Saves a new entity reactively.
     *
     * @param  object The validated request body.
     * @return        A {@link Mono} emitting {@code 201 Created} with the
     *                saved body.
     */
    // Spring's @Validated, not Jakarta's @Valid: the body is a type variable, which Hibernate Validator
    // flags as a potential container (HV000272), and only @Validated names groups -- a create checks the
    // RequiredOnCreate presence constraints on top of the default ones, which a replacement does not.
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    default Mono<ResponseEntity<OUT>> save(@Validated({
        Default.class, RequiredOnCreate.class
    }) @RequestBody final IN object) {

        final M model = saveRequestMapper().apply(object);

        return scoped(ignoredScope -> getReactiveInputPortSave().save(model)).next()
            .map(saveResponseMapper())
            .map(WriteReplies::created);
    }
}
