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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.ArrayList;
import java.util.List;

/**
 * The derived files of several derivations of one upload, released together.
 *
 * <p>
 * An attachment may have more than one derivation run on upload. If the second fails after the first produced files
 * on disk, those files must not be left behind: the generated code takes every result through {@link #take}, and
 * releases the batch in a {@code finally} however the upload ended.
 * </p>
 *
 * {@snippet :
 *
 * DerivedFileBatch batch = new DerivedFileBatch();
 *
 * try {
 *
 *     List<DerivedFile> small = batch.take(smalls.derive(upload));
 *     List<DerivedFile> large = batch.take(larges.derive(upload));
 * } finally {
 *
 *     batch.releaseQuietly();
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DerivedFile
 * @since  0.9.0
 */
public final class DerivedFileBatch {

    /** Every file taken so far. */
    private final List<DerivedFile> taken = new ArrayList<>();

    /**
     * Takes the result of one derivation into the batch.
     *
     * @param  files                 what the derivation returned.
     * @return                       the same files, checked to be distinctly named.
     * @throws IllegalStateException when two share a name; the files of this result are released first.
     */
    public List<DerivedFile> take(final List<DerivedFile> files) {

        final List<DerivedFile> checked = DerivedFiles.distinctOrRelease(files);
        taken.addAll(checked);

        return checked;
    }

    /** Releases every file taken, logging what could not be released. Idempotent. */
    public void releaseQuietly() {

        DerivedFiles.releaseQuietly(taken);
    }
}
