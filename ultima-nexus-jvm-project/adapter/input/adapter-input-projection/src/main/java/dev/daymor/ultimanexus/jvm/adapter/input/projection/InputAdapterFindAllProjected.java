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
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.port.input.projection.InputPortFindAllProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for retrieving a page of projected views of an
 * entity.
 *
 * <p>
 * {@code InputAdapterFindAllProjected} bridges the external
 * interface (typically a REST controller) to an
 * {@link InputPortFindAllProjected} input port. The inbound
 * {@link FindAllQuery} is passed straight to the input port; the
 * output pipeline converts the resulting {@link Page} of
 * {@link Projection} records into the outbound wire shape. No
 * input pipeline is needed: the {@link FindAllQuery} carrier is
 * shared between the controller and the input port.
 * </p>
 *
 * {@snippet :
 * public class CompanySummaryController
 *     implements InputAdapterFindAllProjected<UUID, CompanyEntity, CompanySummary, ResponseEntity<?>> {
 *
 *     @Override
 *     public Adaptable<Page<CompanySummary>, ResponseEntity<?>, ResponseEntity<?>> findAllProjectedOutputAdapters() {
 *
 *         return ResponseEntityAdapter.ok();
 *     }
 * }
 * }
 *
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <M>         The {@link Identifiable} source entity the
 *                     projection views.
 * @param  <P>         The {@link Projection} record returned in
 *                     place of the entity.
 * @param  <OUT>       The outbound response type.
 * @author             Malcolm Rozé
 * @see                InputPortFindAllProjected
 * @since              0.9.0
 */
public interface InputAdapterFindAllProjected<I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>, P extends Projection<M>, OUT> {

    /**
     * Returns the input port used to load pages of projected
     * entities.
     *
     * @return The input port.
     */
    InputPortFindAllProjected<I_ADAPTED, M, P> getInputPortFindAllProjected();

    /**
     * Returns the input adapter pipeline that passes the inbound
     * {@link FindAllQuery} through unchanged. Implementations may
     * override to attach instrumentation; the default identity
     * pipeline is sufficient for the common case.
     *
     * @return The input-side pipeline.
     */
    default Adaptable<FindAllQuery<M>, FindAllQuery<M>, OUT> findAllProjectedInputAdapters() {

        return Adaptable.identity();
    }

    /**
     * Returns the output adapter pipeline that translates the
     * resulting {@link Page} of {@link Projection} records into
     * the outbound response type.
     *
     * @return The output-side pipeline.
     */
    Adaptable<Page<P>, OUT, OUT> findAllProjectedOutputAdapters();

    /**
     * Retrieves a page of projected views by delegating to the
     * input port.
     *
     * @param  query The page request, ordering, and filter
     *               carrier.
     * @return       A page of projection records.
     */
    default Page<P> findModelPageProjected(final FindAllQuery<M> query) {

        return getInputPortFindAllProjected().findAllProjected(query);
    }

    /**
     * Retrieves a page of projected views by routing through the
     * input and output pipelines.
     *
     * @param  query The page request, ordering, and filter
     *               carrier.
     * @return       The outbound response carrying the page of
     *               projection records.
     */
    default OUT findAllProjected(final FindAllQuery<M> query) {

        return Adaptable.adaptProcess(query, findAllProjectedInputAdapters(), findAllProjectedOutputAdapters(),
            this::findModelPageProjected);
    }
}
