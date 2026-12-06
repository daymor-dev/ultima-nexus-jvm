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

import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * Thrown when an upload's content type is not one the entity accepts.
 *
 * <p>
 * Reported as {@code 415 Unsupported Media Type}. The accepted list travels on
 * the exception so the response can name what would have been accepted — a bare
 * refusal leaves the caller guessing, and the list is the entity's own
 * declaration rather than anything the caller supplied.
 * </p>
 *
 * {@snippet :
 * throw new UnsupportedFileTypeException("text/html", List.of("audio/mpeg", "audio/flac"));
 * }
 *
 * @author Malcolm Rozé
 * @see    FileSizeExceededException
 * @since  0.9.0
 */
public class UnsupportedFileTypeException extends BaseException {

    /** Serialisation version. */
    private static final long serialVersionUID = 8_142_665_301_977_453_118L;

    /** The machine-readable code carried in the problem detail. */
    private static final String CODE = "unsupported_file_type";

    /** Opens every message, before the declared type. */
    private static final String CONTENT_TYPE = "Content type '";

    /** The types the entity accepts. */
    private final List<String> acceptedTypes;

    /**
     * Constructs the refusal for a type the entity does not accept.
     *
     * @param contentType   The type the upload declared.
     * @param acceptedTypes The types the entity accepts.
     */
    public UnsupportedFileTypeException(final String contentType, final List<String> acceptedTypes) {

        this(contentType, acceptedTypes, null);
    }

    /**
     * Constructs the refusal for a type the entity does not accept, with a
     * cause.
     *
     * @param contentType   The type the upload declared.
     * @param acceptedTypes The types the entity accepts.
     * @param cause         The cause of the exception, can be null.
     */
    public UnsupportedFileTypeException(
        final String contentType, final List<String> acceptedTypes, @Nullable final Throwable cause) {

        super(CODE,
            CONTENT_TYPE + contentType + "' is not accepted. Accepted: " + String.join(", ", acceptedTypes) + '.',
            cause);
        this.acceptedTypes = List.copyOf(acceptedTypes);
    }

    /**
     * Constructs the refusal for bytes that are not what the upload declared them to be.
     *
     * <p>
     * For a content check that read the bytes: the declared type may well be an accepted one, and the message
     * says what the check found instead of implying the declaration was wrong.
     * </p>
     *
     * {@snippet :
     * throw new UnsupportedFileTypeException("audio/mpeg", List.of("audio/*"), "no audio stream", cause);
     * }
     *
     * @param contentType   The type the upload declared.
     * @param acceptedTypes The types the entity accepts.
     * @param reason        What the check found in the bytes, a short phrase.
     * @param cause         The cause of the exception, can be null.
     */
    public UnsupportedFileTypeException(
        final String contentType, final List<String> acceptedTypes, final String reason,
        @Nullable final Throwable cause) {

        super(CODE,
            CONTENT_TYPE
                + contentType
                + "' is not accepted: "
                + reason
                + ". Accepted: "
                + String.join(", ", acceptedTypes)
                + '.',
            cause);
        this.acceptedTypes = List.copyOf(acceptedTypes);
    }

    /**
     * The content types the entity accepts.
     *
     * <p>
     * Kept on the exception so a handler can list them back to the caller
     * instead of answering with a refusal that names no alternative.
     * </p>
     *
     * {@snippet :
     * catch (final UnsupportedFileTypeException exception) {
     *     response.setHeader("Accept", String.join(", ", exception.getAcceptedTypes()));
     * }
     * }
     *
     * @return The accepted content types.
     */
    public List<String> getAcceptedTypes() {

        return List.copyOf(acceptedTypes);
    }
}
