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

package dev.daymor.ultimanexus.jvm.application.exception;

import org.jspecify.annotations.Nullable;

/**
 * Thrown when an upload is larger than the entity accepts.
 *
 * <p>
 * Reported as {@code 413 Content Too Large}. Raised as the bytes pass rather
 * than after the body has been read, so an oversized upload is refused without
 * having been streamed into the store first.
 * </p>
 *
 * {@snippet :
 * throw new FileSizeExceededException(31_000_000L, 25_000_000L);
 * }
 *
 * @author Malcolm Rozé
 * @see    UnsupportedFileTypeException
 * @since  0.9.0
 */
public class FileSizeExceededException extends BaseException {

    /** Serialisation version. */
    private static final long serialVersionUID = 5_209_774_318_640_552_931L;

    /** The machine-readable code carried in the problem detail. */
    private static final String CODE = "file_size_exceeded";

    /** The ceiling the upload passed. */
    private final long maximumBytes;

    /**
     * Constructs the refusal for an upload past the ceiling.
     *
     * @param uploadedBytes The count reached when the upload was refused.
     * @param maximumBytes  The ceiling the entity declared.
     */
    public FileSizeExceededException(final long uploadedBytes, final long maximumBytes) {

        this(uploadedBytes, maximumBytes, null);
    }

    /**
     * Constructs the refusal for an upload past the ceiling, with a cause.
     *
     * @param uploadedBytes The count reached when the upload was refused.
     * @param maximumBytes  The ceiling the entity declared.
     * @param cause         The cause of the exception, can be null.
     */
    public FileSizeExceededException(
        final long uploadedBytes, final long maximumBytes, @Nullable final Throwable cause) {

        super(CODE, "Upload reached " + uploadedBytes + " bytes, which is past the " + maximumBytes + "-byte maximum.",
            cause);
        this.maximumBytes = maximumBytes;
    }

    /**
     * The ceiling the entity declared.
     *
     * <p>
     * Kept on the exception so a handler can tell the caller what would fit,
     * rather than only that the attempt was too large.
     * </p>
     *
     * {@snippet :
     * catch (final FileSizeExceededException exception) {
     *     log.warn("Upload refused; maximum is {} bytes", exception.getMaximumBytes());
     * }
     * }
     *
     * @return The maximum accepted byte count.
     */
    public long getMaximumBytes() {

        return maximumBytes;
    }
}
