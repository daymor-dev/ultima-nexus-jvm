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

package dev.daymor.ultimanexus.jvm.configuration.spring.file;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;

/**
 * Deletes an entity's row together with the files attached to it: the attachment rows go in the delete's
 * transaction and the stored objects are deleted once it has committed.
 *
 * <p>
 * The row is deleted first, so an id that addresses no row, a failed precondition or a refused write leaves
 * the attachments untouched. The objects no attachment row uses any more are deleted after the commit, so a
 * rolled-back delete keeps every row and every object. A store that cannot delete an object does not undo the
 * row delete: the failure is logged and the object stays in the store.
 * </p>
 *
 * {@snippet :
 *
 * CascadingFileDelete.run(fileStoragePort, id, List.of(trackFileAttachments::detachAll), () -> port.deleteById(id));
 * }
 *
 * @author Malcolm Rozé
 * @see    AfterCommitFileRemoval
 * @since  0.9.0
 */
public final class CascadingFileDelete {

    private CascadingFileDelete() {

        // Not instantiable
    }

    /**
     * Runs the delete, then removes the files of the deleted row.
     *
     * @param <I>       the entity's id type.
     * @param storage   where the objects live.
     * @param id        the id of the row being deleted.
     * @param detachers per attachment, removes the row's files and returns the objects left unused.
     * @param delete    deletes the row.
     */
    public static <I> void run(
        final FileStoragePort storage, final I id, final List<Function<I, List<FileRef>>> detachers,
        final Runnable delete) {

        Objects.requireNonNull(storage, "storage");
        Objects.requireNonNull(detachers, "detachers");
        Objects.requireNonNull(delete, "delete");

        delete.run();

        final List<FileRef> abandoned = new ArrayList<>();

        for (final Function<I, List<FileRef>> detacher: detachers) {

            abandoned.addAll(detacher.apply(id));
        }
        AfterCommitFileRemoval.scheduleLogged(storage, abandoned);
    }
}
