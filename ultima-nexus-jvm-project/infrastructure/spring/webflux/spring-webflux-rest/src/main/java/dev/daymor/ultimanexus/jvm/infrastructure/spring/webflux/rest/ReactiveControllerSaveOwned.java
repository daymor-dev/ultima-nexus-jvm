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

import jakarta.validation.groups.Default;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSave;
import dev.daymor.ultimanexus.jvm.application.port.input.reactive.ReactiveInputPortSaveOwned;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * The create endpoint of an entity whose rows belong to a subject.
 *
 * <p>
 * Replaces {@link ReactiveControllerSave}'s create, whose body resolved the scope
 * and then discarded it — {@code scoped(ignoredScope -> save(model))}. Discarding it
 * is what left the write side of row ownership unenforced: the read narrowing kept a
 * caller from seeing another subject's rows while the create endpoint happily stored
 * a row under any owner the body named, or under none at all.
 * </p>
 *
 * <p>
 * The scope is therefore passed to the port rather than ignored, and the port decides
 * the owner. Everything else about the endpoint is unchanged, including the
 * {@code 201} and the response mapping, so an owned entity's create differs from an
 * unowned one only in who gets to say whose row it is.
 * </p>
 *
 * {@snippet :
 * public class NoteController implements ReactiveControllerSaveOwned<UUID, NoteRequest, Note, NoteResponse> {}
 * }
 *
 * @param  <I>   The ID of type Comparable and Serializable.
 * @param  <IN>  The request body type.
 * @param  <M>   The {@link Identifiable} model.
 * @param  <OUT> The response body type.
 * @author       Malcolm Rozé
 * @see          ReactiveControllerSave
 * @since        0.9.0
 */
public interface ReactiveControllerSaveOwned<I extends Comparable<? super I> & Serializable, IN,
    M extends Identifiable<I>, OUT> extends ReactiveControllerSave<I, IN, M, OUT> {

    /**
     * Returns the reactive input port for saving a row the caller may own.
     *
     * @return The reactive input port.
     */
    ReactiveInputPortSaveOwned<I, M> getReactiveInputPortSaveOwned();

    /**
     * Supplies the owned port where the unowned contract asks for the plain one, so a
     * caller reaching this entity through the unowned surface still gets the narrowing
     * rather than bypassing it.
     *
     * @return The owned port.
     */
    @Override
    default ReactiveInputPortSave<I, M> getReactiveInputPortSave() {

        return getReactiveInputPortSaveOwned();
    }

    /**
     * Saves a new row, with the owner decided by the caller's scope.
     *
     * @param  object The validated request body.
     * @return        A {@link Mono} emitting {@code 201 Created} with the saved body.
     */
    // Spring's @Validated, not Jakarta's @Valid: the body is a type variable, which Hibernate Validator
    // flags as a potential container (HV000272), and only @Validated names groups -- a create checks the
    // RequiredOnCreate presence constraints on top of the default ones, which a replacement does not.
    @Override
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    default Mono<ResponseEntity<OUT>> save(@Validated({
        Default.class, RequiredOnCreate.class
    }) @RequestBody final IN object) {

        final M model = saveRequestMapper().apply(object);

        return scoped(scope -> getReactiveInputPortSaveOwned().save(scope, model)).next()
            .map(saveResponseMapper())
            .map(WriteReplies::created);
    }
}
