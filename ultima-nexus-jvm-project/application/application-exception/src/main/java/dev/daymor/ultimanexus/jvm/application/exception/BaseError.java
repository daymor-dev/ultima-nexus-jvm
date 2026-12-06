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
import java.io.Serializable;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.SuperBuilder;

/**
 * Immutable data transfer object representing an error response.
 *
 * <p>
 * {@code BaseError} serves as the standard error representation
 * within the Ultima Nexus application layer. It carries an error
 * {@link #code} and a human-readable {@link #message}, and is
 * typically used to transport error details across architectural
 * boundaries (for example, from an input port to a REST controller
 * that serializes the error into an API response).
 * </p>
 *
 * <p>
 * Instances are created through the Lombok-generated builder
 * provided by {@code @SuperBuilder}. The companion method
 * {@link BaseException#toError()} converts any
 * {@link BaseException} into a {@code BaseError} automatically.
 * </p>
 *
 * {@snippet :
 *
 * BaseError error = BaseError.builder().code("not_found").message("Company not found with ID: 123").build();
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException#toError()
 * @since  0.9.0
 */
@Getter
@RequiredArgsConstructor
@SuperBuilder(toBuilder = true)
public class BaseError implements Serializable {

    @Serial
    private static final long serialVersionUID = 7210088407393017951L;

    /**
     * A code representing the error.
     */
    private final String code;

    /**
     * The error message.
     */
    private final String message;
}
