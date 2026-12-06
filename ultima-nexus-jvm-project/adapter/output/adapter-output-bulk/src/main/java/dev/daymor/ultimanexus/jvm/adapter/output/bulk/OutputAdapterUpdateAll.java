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

package dev.daymor.ultimanexus.jvm.adapter.output.bulk;

import java.io.Serializable;
import java.util.List;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortUpdateAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for replacing a batch of existing entities in
 * the data store.
 *
 * <p>
 * {@code OutputAdapterUpdateAll} implements
 * {@link OutputPortUpdateAll} and delegates to a
 * data-source-specific batch save via {@link #updateSourceAll(List)}.
 * {@link Adaptable} pipelines convert the model list to the
 * persistence representation before the save and the persisted
 * source list back to models afterward.
 * </p>
 *
 * {@snippet :
 * public class CompanyOutputPort implements OutputAdapterUpdateAll<UUID, Long, CompanyEntity, Company> {
 *
 *     @Override
 *     public List<CompanyEntity> updateSourceAll(List<CompanyEntity> sources) {
 *
 *         return repository.saveAll(sources);
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @param  <S>         The source type.
 * @param  <M>         The {@link Identifiable} model.
 * @author             Malcolm Rozé
 * @see                OutputPortUpdateAll
 * @since              0.9.0
 */
public interface OutputAdapterUpdateAll<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable, S extends Identifiable<I_ADAPTED>,
    M extends Identifiable<I>> extends OutputPortUpdateAll<I, M> {

    /**
     * Replaces the batch of source objects.
     *
     * @param  sources The source objects to replace.
     * @return         The persisted source objects.
     */
    List<S> updateSourceAll(List<S> sources);

    /**
     * Returns the input pipeline that maps the model list to the
     * source list before the batch save.
     *
     * @return The input pipeline; never {@code null}.
     */
    Adaptable<List<? extends M>, List<S>, List<M>> updateAllInputAdapters();

    /**
     * Returns the output pipeline that maps the persisted source
     * list back to the model list.
     *
     * @return The output pipeline; never {@code null}.
     */
    Adaptable<List<S>, List<M>, List<M>> updateAllOutputAdapters();

    @Override
    default List<M> updateAll(final List<? extends M> items) {

        return Adaptable.adaptProcess(items, updateAllInputAdapters(), updateAllOutputAdapters(),
            this::updateSourceAll);
    }
}
