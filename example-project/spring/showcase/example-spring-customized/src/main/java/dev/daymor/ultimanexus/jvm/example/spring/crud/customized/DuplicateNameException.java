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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.io.Serial;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;

/**
 * Domain exception raised when attempting to save a {@link Company}
 * with a name that is already in use.
 *
 * <p>
 * This exception exists to demonstrate how a downstream project can
 * layer a domain-specific exception on top of the framework's
 * {@link BaseException} hierarchy and have a matching
 * {@link CustomExceptionHandler} translate it into an
 * HTTP 409 Conflict response.
 * </p>
 *
 * {@snippet :
 *
 * if (companyRepository.findByName(company.getName()) != null) {
 *
 *     throw new DuplicateNameException("company name already exists: " + company.getName());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    CustomExceptionHandler
 * @since  0.9.0
 */
public class DuplicateNameException extends BaseException {

    /** Stable error code returned with the problem-detail response. */
    public static final String ERROR_CODE = "DUPLICATE_NAME";

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Constructs a new exception with the given message.
     *
     * @param message The error message.
     */
    public DuplicateNameException(final String message) {

        super(ERROR_CODE, message);
    }
}
