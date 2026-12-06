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

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.exception.ControllerExceptionHandler;

/**
 * Application-specific exception handler that extends the framework
 * {@link ControllerExceptionHandler} to add a mapping for
 * {@link DuplicateNameException}.
 *
 * <p>
 * Extending the framework handler keeps all of its default
 * {@link dev.daymor.ultimanexus.jvm.application.exception.BaseException
 * BaseException} routing behaviour while letting the application
 * add new mappings for its own exceptions. The handler returns an
 * RFC 9457 {@link ProblemDetail} body with HTTP 409 Conflict.
 * </p>
 *
 * {@snippet :
 *
 * // Thrown from a service:
 * throw new DuplicateNameException("name already in use");
 *
 * // Produces HTTP 409 with body:
 * // { "type": "about:blank", "status": 409, "title": "Duplicate name",
 * // "detail": "name already in use" }
 * }
 *
 * @author Malcolm Rozé
 * @see    DuplicateNameException
 * @see    ControllerExceptionHandler
 * @since  0.9.0
 */
@RestControllerAdvice
public class CustomExceptionHandler extends ControllerExceptionHandler {

    /** Problem-detail title for duplicate-name responses. */
    private static final String DUPLICATE_TITLE = "Duplicate name";

    /**
     * Creates a handler that delegates to the framework's
     * {@link ControllerExceptionHandler}. The
     * {@link ValidationProblemDetailFactory} bean comes from the
     * framework auto-configuration.
     *
     * @param validationProblemDetailFactory the factory injected by
     *                                       Spring.
     */
    public CustomExceptionHandler(final ValidationProblemDetailFactory validationProblemDetailFactory) {

        super(validationProblemDetailFactory);
    }

    /**
     * Maps {@link DuplicateNameException} to HTTP 409 Conflict with
     * an RFC 9457 problem-detail body.
     *
     * @param  exception The exception to map.
     * @return           The HTTP 409 response with problem detail.
     */
    @ExceptionHandler(DuplicateNameException.class)
    public ResponseEntity<ProblemDetail> handleDuplicateName(final DuplicateNameException exception) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, exception.getMessage());
        problem.setTitle(DUPLICATE_TITLE);
        problem.setProperty("code", exception.getCode());
        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }
}
