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

/**
 * Exception indicating that a requested entity could not be found.
 *
 * <p>
 * {@code NotFoundException} is thrown when a lookup by identifier
 * yields no result. It carries the fixed error code
 * {@code "not_found"} and is typically translated into an HTTP 404
 * Not Found by the adapter layer. Input ports such as
 * {@code InputPortFindById} use this exception internally to signal
 * that the requested entity does not exist.
 * </p>
 *
 * {@snippet :
 *
 * public Company findById(Long id) {
 *
 *     return repository.findById(id).orElseThrow(() -> new NotFoundException(Company.class, id));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BaseException
 * @since  0.9.0
 */
public class NotFoundException extends BaseException {

    @Serial
    private static final long serialVersionUID = 4942737988869587304L;

    /**
     * Default message for not-found exception: "{} not found".
     */
    private static final String MESSAGE_NOT_FOUND = "{} not found";

    /**
     * Default message for not-found exception: "{} not found with ID :".
     */
    private static final String MESSAGE_NOT_FOUND_WITH_ID = MESSAGE_NOT_FOUND + " with ID : ";

    /**
     * The NotFoundException error code.
     */
    private static final String NOT_FOUND = "not_found";

    /**
     * Constructs a new NotFoundException with the given object name.
     *
     * @param objectName The name of the object that wasn't found.
     */
    public NotFoundException(final String objectName) {

        super(NOT_FOUND, MESSAGE_NOT_FOUND.replace("{}", objectName));
    }

    /**
     * Constructs a new NotFoundException with the given object name and
     * expected ID.
     *
     * @param objectName The name of the object that wasn't found.
     * @param id         The id of the object that wasn't found.
     */
    public NotFoundException(final String objectName, final Object id) {

        super(NOT_FOUND, MESSAGE_NOT_FOUND_WITH_ID.replace("{}", objectName) + id);
    }

    /**
     * Constructs a new NotFoundException with the given object class and
     * expected ID.
     *
     * @param objectClass The class of the object that wasn't found.
     * @param id          The id of the object that wasn't found.
     */
    public NotFoundException(final Class<?> objectClass, final Object id) {

        this(objectClass.getSimpleName(), id);
    }
}
