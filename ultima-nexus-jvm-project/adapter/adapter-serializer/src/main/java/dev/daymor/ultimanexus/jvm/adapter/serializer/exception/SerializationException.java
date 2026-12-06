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

package dev.daymor.ultimanexus.jvm.adapter.serializer.exception;

import java.io.Serial;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * Exception indicating that a serialization or deserialization
 * operation has failed.
 *
 * <p>
 * {@code SerializationException} is thrown by
 * {@link dev.daymor.ultimanexus.jvm.adapter.serializer.BaseSerializer}
 * implementations when the underlying serialization library
 * encounters an error. It carries the fixed error code
 * {@code "serialization_error"} and is typically translated into
 * an HTTP 500 Internal Server Error by the adapter layer.
 * </p>
 *
 * {@snippet :
 * public class JsonSerializer implements BaseSerializer<String> {
 *
 *     @Override
 *     public String serialize(Object object) {
 *
 *         try {
 *
 *             return objectMapper.writeValueAsString(object);
 *         } catch (JsonProcessingException e) {
 *
 *             throw new SerializationException("Failed to serialize object", e);
 *         }
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class SerializationException extends BaseException {

    @Serial
    private static final long serialVersionUID = 3770535555755184627L;

    /**
     * The SerializationException error code.
     */
    private static final String SERIALIZATION_ERROR = "serialization_error";

    /**
     * Constructs a new SerializationException with the given message.
     *
     * @param message The error message.
     */
    public SerializationException(final String message) {

        super(SERIALIZATION_ERROR, message);
    }

    /**
     * Constructs a new SerializationException with the given message and cause.
     *
     * @param message The error message.
     * @param cause   The cause of the exception as a Throwable.
     */
    public SerializationException(final String message, final Throwable cause) {

        super(SERIALIZATION_ERROR, message, cause);
    }
}
