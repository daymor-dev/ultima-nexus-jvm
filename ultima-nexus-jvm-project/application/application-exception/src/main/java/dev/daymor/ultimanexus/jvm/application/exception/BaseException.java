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

import lombok.Getter;
import org.jspecify.annotations.Nullable;

/**
 * Root exception class for the Ultima Nexus application layer.
 *
 * <p>
 * {@code BaseException} extends {@link RuntimeException} and adds a
 * machine-readable error {@link #code} alongside the standard
 * human-readable message. All application-specific exceptions (such as
 * {@link NotFoundException} and {@link InvalidInputException}) extend
 * this class, forming a consistent exception hierarchy that adapters
 * can translate into appropriate responses.
 * </p>
 *
 * <p>
 * Every {@code BaseException} can be converted to a {@link BaseError}
 * DTO via {@link #toError()}, enabling clean separation between the
 * exception thrown inside the application layer and the error
 * representation returned to the caller.
 * </p>
 *
 * {@snippet :
 * public class YourException extends BaseException {
 *
 *     public YourException(final String message, final Throwable cause) {
 *
 *         super("EXCEPTION_CODE", message, cause);
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Getter
public class BaseException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 2029927372131863503L;

    /**
     * A code representing the error.
     */
    private final String code;

    /**
     * Constructs a new BaseException with the given code and message.
     *
     * @param code    A code representing the error.
     * @param message The error message.
     */
    protected BaseException(final String code, final String message) {

        this(code, message, null);
    }

    /**
     * Constructs a new BaseException with the given code, message, and cause.
     *
     * @param code    A code representing the error.
     * @param message The error message.
     * @param cause   The cause of the exception as a Throwable.
     */
    protected BaseException(final String code, final String message, @Nullable final Throwable cause) {

        super(message, cause);
        this.code = code;
    }

    /**
     * Converts this exception to a {@link BaseError} DTO.
     *
     * {@snippet :
     *
     * try {
     *
     *     inputPort.findById(id);
     * } catch (BaseException e) {
     *
     *     BaseError error = e.toError();
     * }
     * }
     *
     * @return A {@link BaseError} containing this exception's code
     *         and message.
     */
    public BaseError toError() {

        return BaseError.builder().code(getCode()).message(getMessage()).build();
    }
}
