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
 * Thrown when a file-storage operation fails.
 *
 * <p>
 * The vendor-neutral failure the active {@link FileStoragePort} raises for an
 * I/O error or a missing object, so callers and the generated endpoints never
 * catch an object-store library's own exception type. The active backend
 * translates its library exception into this one.
 * </p>
 *
 * {@snippet :
 *
 * try {
 *
 *     fileStoragePort.retrieve(ref);
 * } catch (FileStorageException exception) {
 *
 *     log.error("could not read stored object", exception);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStoragePort
 * @since  0.9.0
 */
public class FileStorageException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Creates an exception with a message.
     *
     * @param message the detail message.
     */
    public FileStorageException(final String message) {

        super(message);
    }

    /**
     * Creates an exception with a message and cause.
     *
     * @param message the detail message.
     * @param cause   the underlying I/O or object-store failure.
     */
    public FileStorageException(final String message, final Throwable cause) {

        super(message, cause);
    }
}
