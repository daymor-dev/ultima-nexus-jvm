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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.writable;

import java.io.Serializable;

import jakarta.validation.groups.Default;

import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import dev.daymor.ultimanexus.jvm.adapter.input.writable.InputAdapterSave;
import dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Spring MVC controller interface for saving a new entity.
 *
 * <p>
 * Implement this interface in a {@code @RestController} to expose a
 * {@code POST} endpoint that delegates to an
 * {@link InputAdapterSave} for entity creation.
 * </p>
 *
 * {@snippet :
 * @RestController
 * @RequestMapping("/api/items")
 * public class MyController implements MvcControllerSave<UUID, Long, Dto, Item> {
 *
 *     private final InputAdapterSave<UUID, Long, Dto, Item, ResponseEntity<?>> adapter;
 *
 *     @Override
 *     public InputAdapterSave//
 *     <UUID, Long, Dto, Item,//
 *         ResponseEntity<?>> getInputAdapterSave() {
 *
 *         return adapter;
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <IN>        The input type.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @since              0.9.0
 */
public interface MvcControllerSave<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, IN, M extends Identifiable<I_ADAPTED>> {

    /**
     * Returns the input adapter to save.
     *
     * @return The input adapter to save.
     */
    InputAdapterSave<I, I_ADAPTED, IN, M, ResponseEntity<?>> getInputAdapterSave();

    /**
     * Saves a model.
     *
     * @param  object The {@link Identifiable} to save.
     * @return        A {@link ResponseEntity} containing the saved model.
     */
    // Spring's @Validated, not Jakarta's @Valid: the body is a type variable, which Hibernate Validator
    // flags as a potential container (HV000272), and only @Validated names groups -- a create checks the
    // RequiredOnCreate presence constraints on top of the default ones, which a replacement does not.
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    default ResponseEntity<?> save(@Validated({
        Default.class, RequiredOnCreate.class
    }) @RequestBody final IN object) {

        return getInputAdapterSave().save(object);
    }
}
