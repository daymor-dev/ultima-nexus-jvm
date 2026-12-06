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

package dev.daymor.ultimanexus.jvm.adapter.output.writable;

import dev.daymor.ultimanexus.jvm.adapter.Adaptable;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable;

/**
 * Output adapter for persisting an entity in the data store.
 *
 * <p>
 * {@code OutputAdapterSave} implements {@link OutputPortSave} and
 * delegates to a data-source-specific save operation via
 * {@link #saveSource(Identifiable)}. {@link Adaptable} pipelines
 * convert the domain model before the save and the persisted
 * source back into the domain model afterward.
 * </p>
 *
 * {@snippet :
 * public class CompanyOutputPort implements OutputAdapterSave<CompanyEntity, Company> {
 *
 *     @Override
 *     public CompanyEntity saveSource(CompanyEntity source) {
 *
 *         return repository.save(source);
 *     }
 * }
 * }
 *
 * @param  <S> The source type.
 * @param  <M> The {@link Identifiable} model.
 * @author     Malcolm Rozé
 * @see        OutputPortSave
 * @since      0.9.0
 */
public interface OutputAdapterSave<S extends Identifiable<?>, M extends Identifiable<?>> extends OutputPortSave<M> {

    /**
     * Saves the source object.
     *
     * @param  source The source object to save.
     * @return        The saved source object.
     */
    S saveSource(S source);

    /**
     * Gets the input adapters to adapt the model before saving the
     * source object.
     *
     * @return The input adapters.
     */
    Adaptable<M, S, M> saveInputAdapters();

    /**
     * Gets the output adapters to adapt the source object after
     * saving the object.
     *
     * @return The output adapters.
     */
    Adaptable<S, M, M> saveOutputAdapters();

    @Override
    default M save(final M model) {

        return Adaptable.adaptProcess(model, saveInputAdapters(), saveOutputAdapters(), this::saveSource);
    }
}
