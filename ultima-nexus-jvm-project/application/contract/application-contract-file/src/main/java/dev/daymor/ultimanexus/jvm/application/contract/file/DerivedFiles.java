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

import java.io.UncheckedIOException;
import java.util.Collection;
import java.util.List;

/**
 * Releasing and checking the result of a derivation as a whole.
 *
 * <p>
 * The generated code takes a derivation's {@linkplain DerivedFile files} through here so that none of the files on
 * disk outlives the work, however it ended.
 * </p>
 *
 * {@snippet :
 *
 * List<DerivedFile> files = DerivedFiles.distinctOrRelease(derivation.derive(upload));
 *
 * try {
 *
 *     store(files);
 * } finally {
 *
 *     DerivedFiles.releaseQuietly(files);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    DerivedFile
 * @since  0.9.0
 */
public final class DerivedFiles {

    /** Reports a file that could not be released. */
    private static final System.Logger LOGGER = System.getLogger(DerivedFiles.class.getName());

    private DerivedFiles() {

        // Not instantiable
    }

    /**
     * Releases every file of a result, even when releasing one fails.
     *
     * <p>
     * A failure to release one file is attached to the first failure and rethrown after the others were tried, so
     * a stuck file never keeps its neighbours on disk.
     * </p>
     *
     * @param  files                the files of one derivation.
     * @throws UncheckedIOException the first release failure, the others suppressed in it.
     */
    public static void releaseAll(final Collection<DerivedFile> files) {

        UncheckedIOException first = null;

        for (final DerivedFile file: files) {

            try {

                file.release();
            } catch (final UncheckedIOException failure) {

                if (first == null) {

                    first = failure;
                } else {

                    first.addSuppressed(failure);
                }
            }
        }

        if (first != null) {

            throw first;
        }
    }

    /**
     * Releases every file of a result, logging, never throwing, what could not be released.
     *
     * <p>
     * For the {@code finally} of the framework's generated code: failing a stored upload, or a derivation job that
     * did its work, because a temporary file could not be deleted would lose more than the file is worth. The
     * failure is logged at {@code WARNING} with the file's name.
     * </p>
     *
     * @param files the files of one derivation.
     */
    public static void releaseQuietly(final Collection<DerivedFile> files) {

        for (final DerivedFile file: files) {

            try {

                file.release();
            } catch (final UncheckedIOException failure) {

                LOGGER.log(System.Logger.Level.WARNING, "Could not release the derived file " + file.name(), failure);
            }
        }
    }

    /**
     * Checks a derivation's files are distinctly named, releasing them all when they are not.
     *
     * @param  files                 what one derivation returned.
     * @return                       the same files.
     * @throws IllegalStateException when two share a name; none of the files is left on disk.
     */
    public static List<DerivedFile> distinctOrRelease(final List<DerivedFile> files) {

        try {

            return DerivedFile.requireDistinctNames(files);
        } catch (final IllegalStateException duplicate) {

            releaseQuietly(files);
            throw duplicate;
        }
    }
}
