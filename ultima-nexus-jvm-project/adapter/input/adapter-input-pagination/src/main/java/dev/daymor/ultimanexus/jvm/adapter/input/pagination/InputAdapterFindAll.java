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

package dev.daymor.ultimanexus.jvm.adapter.input.pagination;

import java.io.Serializable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.port.input.pagination.InputPortFindAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Input adapter for retrieving a page of entities.
 *
 * <p>
 * {@code InputAdapterFindAll} bridges an external interface (for
 * example, a REST controller) to an {@link InputPortFindAll}
 * input port. {@link Adaptable} pipelines convert the incoming
 * page request and ordering to the framework-agnostic
 * {@link FindAllQuery} representation and convert the resulting
 * {@link Page} to the outbound wire format.
 * </p>
 *
 * {@snippet :
 * public class MyController
 *     implements InputAdapterFindAll<PageableDto, UUID, Company, ResponseEntity<PageDto<CompanyDto>>> {
 *
 *     @Override
 *     public
 *         Adaptable<PageableDto, FindAllQuery<Company>, ResponseEntity<PageDto<CompanyDto>>> findAllInputAdapters() {
 *
 *         return Adaptable.from(PageableDto::toFindAllQuery);
 *     }
 *
 *     @Override
 *     public
 *         Adaptable<Page<Company>, ResponseEntity<PageDto<CompanyDto>>, ResponseEntity<PageDto<CompanyDto>>>
 *         findAllOutputAdapters() {
 *
 *         return Adaptable.from(page -> ResponseEntity.ok(mapper.toDto(page)));
 *     }
 * }
 * }
 *
 * @param  <IN>        The inbound request type (for example, a
 *                     DTO carrying page/size/sort query params).
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <M>         The {@link Identifiable} model.
 * @param  <OUT>       The outbound response type.
 * @author             Malcolm Rozé
 * @see                InputPortFindAll
 * @since              0.9.0
 */
public interface InputAdapterFindAll<IN, I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable,
    M extends Identifiable<I_ADAPTED>, OUT> {

    /**
     * Returns the input port used to load pages of entities.
     *
     * @return The input port.
     */
    InputPortFindAll<I_ADAPTED, M> getInputPortFindAll();

    /**
     * Returns the input adapter pipeline that translates the
     * inbound request into a framework-agnostic
     * {@link FindAllQuery}.
     *
     * @return The input-side pipeline.
     */
    Adaptable<IN, FindAllQuery<M>, OUT> findAllInputAdapters();

    /**
     * Returns the output adapter pipeline that translates the
     * resulting {@link Page} of models into the outbound
     * response type.
     *
     * @return The output-side pipeline.
     */
    Adaptable<Page<M>, OUT, OUT> findAllOutputAdapters();

    /**
     * Retrieves a page of models using the given query by
     * delegating to the input port.
     *
     * @param  query The page request, ordering, and fetch plan.
     * @return       A page of models.
     */
    default Page<M> findModelPage(final FindAllQuery<M> query) {

        return getInputPortFindAll().findAll(query);
    }

    /**
     * Retrieves a page of entities using the inbound
     * representation and returns the outbound response type.
     *
     * @param  request The inbound request.
     * @return         The outbound response.
     */
    default OUT findAll(final IN request) {

        return Adaptable.adaptProcess(request, findAllInputAdapters(), findAllOutputAdapters(), this::findModelPage);
    }
}
