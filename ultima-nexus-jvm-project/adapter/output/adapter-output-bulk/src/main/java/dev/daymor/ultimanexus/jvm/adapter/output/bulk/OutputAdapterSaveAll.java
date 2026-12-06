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

import java.util.List;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortSaveAll;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for persisting a batch of new entities in the
 * data store.
 *
 * <p>
 * {@code OutputAdapterSaveAll} implements {@link OutputPortSaveAll}
 * and delegates to a data-source-specific batch save via
 * {@link #saveSourceAll(List)}. {@link Adaptable} pipelines
 * convert the model list to the persistence representation before
 * the save and the persisted source list back to models
 * afterward.
 * </p>
 *
 * {@snippet :
 * public class CompanyOutputPort implements OutputAdapterSaveAll<CompanyEntity, Company> {
 *
 *     @Override
 *     public List<CompanyEntity> saveSourceAll(List<CompanyEntity> sources) {
 *
 *         return repository.saveAll(sources);
 *     }
 * }
 * }
 *
 * @param  <S> The source type.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortSaveAll
 * @since      0.9.0
 */
public interface OutputAdapterSaveAll<S extends Identifiable<?>, M extends Identifiable<?>>
    extends OutputPortSaveAll<M> {

    /**
     * Persists the batch of source objects.
     *
     * @param  sources The source objects to save.
     * @return         The saved source objects.
     */
    List<S> saveSourceAll(List<S> sources);

    /**
     * Returns the input pipeline that maps the model list to the
     * source list before the batch save.
     *
     * @return The input pipeline; never {@code null}.
     */
    Adaptable<List<? extends M>, List<S>, List<M>> saveAllInputAdapters();

    /**
     * Returns the output pipeline that maps the persisted source
     * list back to the model list.
     *
     * @return The output pipeline; never {@code null}.
     */
    Adaptable<List<S>, List<M>, List<M>> saveAllOutputAdapters();

    @Override
    default List<M> saveAll(final List<? extends M> items) {

        return Adaptable.adaptProcess(items, saveAllInputAdapters(), saveAllOutputAdapters(), this::saveSourceAll);
    }
}
