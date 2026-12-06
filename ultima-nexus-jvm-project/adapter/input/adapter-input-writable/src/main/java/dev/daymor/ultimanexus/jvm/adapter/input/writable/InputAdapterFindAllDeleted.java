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

package dev.daymor.ultimanexus.jvm.adapter.input.writable;

import java.io.Serializable;
import java.util.List;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.input.writable.InputPortFindAllDeleted;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for listing the soft-deleted entities.
 *
 * <p>
 * {@code InputAdapterFindAllDeleted} bridges an external interface (for
 * example, a REST controller) to an {@link InputPortFindAllDeleted} input
 * port. The {@link Adaptable} output pipeline converts the resulting
 * {@link List} of models into the outbound wire format — typically a list
 * of response DTOs wrapped in a {@code ResponseEntity}.
 * </p>
 *
 * {@snippet :
 * public class DraftController implements InputAdapterFindAllDeleted<UUID, Draft, ResponseEntity<List<DraftDto>>> {
 *
 *     @Override
 *     public
 *         Adaptable<List<Draft>, ResponseEntity<List<DraftDto>>, ResponseEntity<List<DraftDto>>>
 *         findAllDeletedOutputAdapters() {
 *
 *         return Adaptable.from(models -> ResponseEntity.ok(mapper.toDtos(models)));
 *     }
 * }
 * }
 *
 * @param  <I_ADAPTED> The adapted ID of type Comparable and Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The outbound response type.
 * @author             Malcolm Rozé
 * @see                InputPortFindAllDeleted
 * @since              0.9.0
 */
public interface InputAdapterFindAllDeleted<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Returns the input port used to list the soft-deleted entities.
     *
     * @return The input port.
     */
    InputPortFindAllDeleted<I_ADAPTED, M> getInputPortFindAllDeleted();

    /**
     * Returns the output adapter pipeline that translates the resulting
     * {@link List} of models into the outbound response type.
     *
     * @return The output-side pipeline.
     */
    Adaptable<List<M>, OUT, OUT> findAllDeletedOutputAdapters();

    /**
     * Lists the soft-deleted models by delegating to the input port.
     *
     * @param  ignored The identity trigger; the read takes no input.
     * @return         The soft-deleted models, never {@code null}.
     */
    default List<M> findAllDeletedModels(final Void ignored) {

        return getInputPortFindAllDeleted().findAllDeleted();
    }

    /**
     * Lists the soft-deleted entities and returns the outbound response
     * type.
     *
     * @return The outbound response.
     */
    default OUT findAllDeleted() {

        return Adaptable.adaptProcess(null, Adaptable.<Void, OUT>identity(), findAllDeletedOutputAdapters(),
            this::findAllDeletedModels);
    }
}
