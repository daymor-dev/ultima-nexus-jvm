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

package dev.daymor.ultimanexus.jvm.adapter.input.projection;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.InputPortFindByIdProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for retrieving a single projected view of an
 * entity by its identifier.
 *
 * <p>
 * {@code InputAdapterFindByIdProjected} bridges the external
 * interface (typically a REST controller) to the
 * {@link InputPortFindByIdProjected} input port. The input pipeline
 * converts the incoming identifier into its adapted form before
 * the lookup; the output pipeline converts the resulting
 * {@link Projection} record into the outbound wire shape. The
 * {@code Projected} suffix lets a controller implement this
 * alongside the full {@code
 * dev.daymor.ultimanexus.jvm.adapter.input.readable.InputAdapterFindById
 * InputAdapterFindById} without a generic-parameter clash.
 * </p>
 *
 * {@snippet :
 * public class CompanySummaryController
 *     implements InputAdapterFindByIdProjected<String, UUID, CompanyEntity, CompanySummary, ResponseEntity<?>> {
 *
 *     @Override
 *     public Adaptable<String, UUID, ResponseEntity<?>> findByIdProjectedInputAdapters() {
 *
 *         return Adaptable.from(UUID::fromString);
 *     }
 *
 *     @Override
 *     public Adaptable<CompanySummary, ResponseEntity<?>, ResponseEntity<?>> findByIdProjectedOutputAdapters() {
 *
 *         return ResponseEntityAdapter.ok();
 *     }
 * }
 * }
 *
 * @param  <I>         The inbound ID of type Comparable and
 *                     Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable consumed by the input port.
 * @param  <M>         The {@link Identifiable} source entity the
 *                     projection views.
 * @param  <P>         The {@link Projection} record returned in
 *                     place of the entity.
 * @param  <OUT>       The outbound response type.
 * @author             Malcolm Rozé
 * @see                InputPortFindByIdProjected
 * @since              0.9.0
 */
public interface InputAdapterFindByIdProjected<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, M extends Identifiable<I_ADAPTED>,
    P extends Projection<M>, OUT> {

    /**
     * Returns the input port used to load the projected entity.
     *
     * @return The input port.
     */
    InputPortFindByIdProjected<I_ADAPTED, M, P> getInputPortFindByIdProjected();

    /**
     * Returns the input adapter pipeline that translates the
     * inbound identifier into its adapted form.
     *
     * @return The input-side pipeline.
     */
    Adaptable<I, I_ADAPTED, OUT> findByIdProjectedInputAdapters();

    /**
     * Returns the output adapter pipeline that translates the
     * resulting {@link Projection} record into the outbound
     * response type.
     *
     * @return The output-side pipeline.
     */
    Adaptable<P, OUT, OUT> findByIdProjectedOutputAdapters();

    /**
     * Loads the projected view of the entity with the given
     * adapted identifier by delegating to the input port.
     *
     * @param  id The adapted identifier of the entity to project.
     * @return    The projection record.
     */
    default P findModelByIdProjected(final I_ADAPTED id) {

        return getInputPortFindByIdProjected().findByIdProjected(id);
    }

    /**
     * Retrieves a projected view of the entity with the given
     * identifier by routing through the input and output
     * pipelines.
     *
     * @param  id The inbound identifier of the entity to project.
     * @return    The outbound response carrying the projection
     *            record.
     */
    default OUT findByIdProjected(final I id) {

        return Adaptable.adaptProcess(id, findByIdProjectedInputAdapters(), findByIdProjectedOutputAdapters(),
            this::findModelByIdProjected);
    }
}
