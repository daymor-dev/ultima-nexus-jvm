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
import dev.daymor.ultimanexus.jvm.application.port.output.bulk.OutputPortDeleteAllById;

/**
 * Output adapter for deleting a batch of entities from the data
 * store by their identifiers.
 *
 * <p>
 * {@code OutputAdapterDeleteAllById} implements
 * {@link OutputPortDeleteAllById} and delegates to a
 * data-source-specific batch deletion via
 * {@link #deleteSourceAllById(List)}. {@link Adaptable} pipelines
 * convert the identifier list before the deletion and run any
 * post-deletion action afterward.
 * </p>
 *
 * {@snippet :
 * public class CompanyOutputPort implements OutputAdapterDeleteAllById<UUID, Long> {
 *
 *     @Override
 *     public Void deleteSourceAllById(List<Long> ids) {
 *
 *         repository.deleteAllByIdInBatch(ids);
 *         return null;
 *     }
 * }
 * }
 *
 * @param  <I>         The ID of type Comparable and Serializable.
 * @param  <I_ADAPTED> The adapted ID of type Comparable and
 *                     Serializable.
 * @author             Malcolm Rozé
 * @see                OutputPortDeleteAllById
 * @since              0.9.0
 */
public interface OutputAdapterDeleteAllById<I extends Comparable<? super I> & Serializable,
    I_ADAPTED extends Comparable<? super I_ADAPTED> & Serializable> extends OutputPortDeleteAllById<I> {

    /**
     * Deletes the batch of source objects identified by an entry
     * in {@code ids}.
     *
     * @param  ids The identifiers of the source objects to delete.
     * @return     Nothing.
     */
    Void deleteSourceAllById(List<I_ADAPTED> ids);

    /**
     * Returns the input pipeline that maps the identifier list to
     * the source identifier list before the batch deletion.
     *
     * @return The input pipeline; never {@code null}.
     */
    Adaptable<List<I>, List<I_ADAPTED>, Void> deleteAllByIdInputAdapters();

    /**
     * Returns the output pipeline that runs any post-deletion
     * action.
     *
     * @return The output pipeline; never {@code null}.
     */
    Adaptable<Void, Void, Void> deleteAllByIdOutputAdapters();

    @Override
    default void deleteAllById(final List<I> ids) {

        Adaptable.adaptProcess(ids, deleteAllByIdInputAdapters(), deleteAllByIdOutputAdapters(),
            this::deleteSourceAllById);
    }
}
