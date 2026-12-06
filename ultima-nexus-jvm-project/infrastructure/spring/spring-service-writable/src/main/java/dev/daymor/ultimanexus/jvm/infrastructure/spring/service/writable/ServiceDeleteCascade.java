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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

/**
 * The seam through which a blocking delete takes what hangs off the deleted row with it, such as the files
 * attached to it.
 *
 * <p>
 * Every delete of a single row, one by one or in a bulk request, performs the row delete through
 * {@link #cascadeDelete(Object, Runnable)}, after its write guards and its existence and precondition checks
 * have passed. The default only performs the delete; a generated service whose entity declares attachments
 * overrides it to remove their rows in the delete's transaction and their stored objects after its commit.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public void cascadeDelete(UUID id, Runnable delete) {
 *
 *     CascadingFileDelete.run(fileStoragePort, id, List.of(trackFileAttachments::detachAll), delete);
 * }
 * }
 *
 * @param  <I> the identifier type of the deleted entity.
 * @author     Malcolm Rozé
 * @see        ServiceDeleteById
 * @since      0.9.0
 */
public interface ServiceDeleteCascade<I> {

    /**
     * Performs the row delete together with what depends on the row.
     *
     * @param id     the id of the row being deleted.
     * @param delete deletes the row; fails when the row cannot be deleted, in which case nothing that depends on
     *               it may be touched.
     */
    default void cascadeDelete(final I id, final Runnable delete) {

        delete.run();
    }
}
