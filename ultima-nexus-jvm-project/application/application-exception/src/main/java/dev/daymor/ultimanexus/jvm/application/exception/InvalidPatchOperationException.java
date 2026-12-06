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

import java.io.Serial;

import org.jspecify.annotations.Nullable;

/**
 * Exception indicating that a parsed PATCH operation violates the
 * structural rules of its wire format.
 *
 * <p>
 * {@code InvalidPatchOperationException} is raised by the patch
 * parsers when the incoming document does not honour the contract
 * of its declared media type — for example, a JSON Patch
 * {@code add} operation missing its {@code value}, a {@code move}
 * missing its {@code from}, an unknown {@code op} verb, or a
 * malformed JSON Pointer. It carries the fixed error code
 * {@code "invalid_patch_operation"} and is typically translated
 * into an HTTP 400 Bad Request by the adapter layer.
 * </p>
 *
 * {@snippet :
 *
 * if (operation.value() == null) {
 *
 *     throw new InvalidPatchOperationException("'add' requires a 'value' field");
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class InvalidPatchOperationException extends BaseException {

    @Serial
    private static final long serialVersionUID = 4_169_817_492_034_512_876L;

    /**
     * Constructs a new InvalidPatchOperationException with the given message.
     *
     * @param message The error message.
     */
    public InvalidPatchOperationException(final String message) {

        this(message, null);
    }

    /**
     * Constructs a new InvalidPatchOperationException with the given
     * message and cause.
     *
     * @param message The error message.
     * @param cause   The cause of the exception as a Throwable.
     */
    public InvalidPatchOperationException(final String message, @Nullable final Throwable cause) {

        super("invalid_patch_operation", message, cause);
    }
}
