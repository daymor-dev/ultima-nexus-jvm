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

import java.io.Serial;

/**
 * Thrown when a stored object a database row points at is missing in the store.
 *
 * <p>
 * A subtype of {@link FileStorageException} so a missing object is told apart
 * from an I/O failure without reading a message: the first is the same
 * not-found answer as a missing row, the second a server fault. It happens when
 * a row outlives its object, for instance when the database and the store were
 * restored from different points in time.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     fileStoragePort.retrieve(ref);
 * } catch (StoredObjectNotFoundException exception) {
 *
 *     log.warn("row without object", exception);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStorageException
 * @since  0.9.0
 */
public class StoredObjectNotFoundException extends FileStorageException {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The deepest cause chain {@link #isCauseOf(Throwable)} walks. */
    private static final int MAX_CAUSE_DEPTH = 16;

    /**
     * Creates an exception with a message and cause.
     *
     * @param message the detail message.
     * @param cause   the store's own missing-object failure.
     */
    public StoredObjectNotFoundException(final String message, final Throwable cause) {

        super(message, cause);
    }

    /**
     * Reports whether a missing stored object is in a failure's cause chain.
     *
     * {@snippet :
     *
     * boolean missing = StoredObjectNotFoundException.isCauseOf(failure);
     * }
     *
     * @param  failure the failure an operation raised.
     * @return         {@code true} when a {@code StoredObjectNotFoundException} is in the chain.
     */
    public static boolean isCauseOf(final Throwable failure) {

        Throwable cause = failure;

        for (int depth = 0; cause != null && depth < MAX_CAUSE_DEPTH; depth++) {

            if (cause instanceof StoredObjectNotFoundException) {

                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }
}
