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
 * Exception indicating that the client provided invalid input.
 *
 * <p>
 * {@code InvalidInputException} is thrown when a request fails
 * validation rules enforced by the application layer (for example,
 * missing required fields or values that violate domain constraints).
 * It carries the fixed error code {@code "invalid_input"} and is
 * typically translated into an HTTP 400 Bad Request by the adapter
 * layer.
 * </p>
 *
 * {@snippet :
 *
 * public Company save(Company company) {
 *
 *     if (company.getName() == null) {
 *
 *         throw new InvalidInputException("Company name is required");
 *     }
 *     return repository.save(company);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class InvalidInputException extends BaseException {

    @Serial
    private static final long serialVersionUID = -7075536906284169758L;

    /**
     * Constructs a new InvalidInputException with the given message.
     *
     * @param message The error message.
     */
    public InvalidInputException(final String message) {

        this(message, null);
    }

    /**
     * Constructs a new InvalidInputException with the given message and cause.
     *
     * @param message The error message.
     * @param cause   The cause of the exception as a Throwable.
     */
    public InvalidInputException(final String message, @Nullable final Throwable cause) {

        super("invalid_input", message, cause);
    }
}
