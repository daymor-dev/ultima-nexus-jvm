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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.service;

import java.util.concurrent.Flow;
import java.util.function.Supplier;

/**
 * The seam through which a reactive delete takes what hangs off the deleted row with it, such as the files
 * attached to it.
 *
 * <p>
 * Every delete of a single row performs the row delete through {@link #cascadeDelete(Object, Supplier)},
 * after its write guards, its existence check and its ownership check have passed, inside the delete's
 * transaction. The default only performs the delete; a generated service whose entity declares attachments
 * overrides it to remove their rows in that transaction and their stored objects after its commit.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public Flow.Publisher<Void> cascadeDelete(UUID id, Supplier<Flow.Publisher<Void>> delete) {
 *
 *     return ReactorFlow.toFlow(R2dbcFileErasure.cascade(fileStoragePort, id, List.of(trackFileAttachments::detachAll),
 *         ReactorFlow.toMono(delete.get())));
 * }
 * }
 *
 * @param  <I> the identifier type of the deleted entity.
 * @author     Malcolm Rozé
 * @see        ReactiveServiceDeleteById
 * @since      0.9.0
 */
public interface ReactiveServiceDeleteCascade<I> {

    /**
     * Performs the row delete together with what depends on the row.
     *
     * @param  id     the id of the row being deleted.
     * @param  delete deletes the row when subscribed to; signals an error when the row cannot be deleted, in
     *                which case nothing that depends on it may be touched.
     * @return        completion once the row and what depends on it are gone.
     */
    default Flow.Publisher<Void> cascadeDelete(final I id, final Supplier<Flow.Publisher<Void>> delete) {

        return delete.get();
    }
}
