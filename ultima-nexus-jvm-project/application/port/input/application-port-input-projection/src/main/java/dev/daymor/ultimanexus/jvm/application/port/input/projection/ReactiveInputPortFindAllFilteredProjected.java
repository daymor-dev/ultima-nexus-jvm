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

package dev.daymor.ultimanexus.jvm.application.port.input.projection;

import java.io.Serializable;
import java.util.concurrent.Flow;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.FindAllQuery;
import dev.daymor.ultimanexus.jvm.application.contract.pagination.Page;
import dev.daymor.ultimanexus.jvm.application.contract.projection.Projection;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.port.output.projection.ReactiveOutputPortFindAllFilteredProjected;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Reactive input port for retrieving one filtered page of projected views of an entity, within the caller's
 * ownership scope.
 *
 * <p>
 * The reactive peer of {@link InputPortFindAllFilteredProjected}.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Page<TrackSummary>> page = service.findAllProjected(scope, filter, query);
 * }
 *
 * @param  <I> The ID of type Comparable and Serializable.
 * @param  <M> The {@link Identifiable} source entity the projection views.
 * @param  <P> The {@link Projection} record returned in place of the entity.
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface ReactiveInputPortFindAllFilteredProjected<I extends Comparable<? super I> & Serializable,
    M extends Identifiable<I>, P extends Projection<M>> extends ReactiveInputPortFindAllProjected<I, M, P> {

    /**
     * Returns the output port the default method delegates to.
     *
     * @return The output port.
     */
    ReactiveOutputPortFindAllFilteredProjected<I, M, P> getReactiveOutputPortFindAllFilteredProjected();

    @Override
    default ReactiveOutputPortFindAllFilteredProjected<I, M, P> getReactiveOutputPortFindAllProjected() {

        return getReactiveOutputPortFindAllFilteredProjected();
    }

    /**
     * Retrieves one page of projected views that match the filter.
     *
     * @param  scope  The rows the caller may read.
     * @param  filter The framework filter request.
     * @param  query  The page request, order and fetch plan.
     * @return        A publisher emitting the one page.
     */
    default Flow.Publisher<Page<P>> findAllProjected(
        final OwnershipScope scope, final FilterRequest filter, final FindAllQuery<M> query) {

        return getReactiveOutputPortFindAllFilteredProjected().findAllProjected(scope, filter, query);
    }
}
