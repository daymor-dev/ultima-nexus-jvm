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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.exception;

import jakarta.persistence.OptimisticLockException;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Maps JPA optimistic-lock failures to HTTP 409 Conflict with an {@code application/problem+json} body, so a
 * {@code @Version} violation reaches the client cleanly instead of as a 500. Hibernate's
 * {@code StaleObjectStateException} extends {@link OptimisticLockException}, so it is covered too.
 *
 * <p>
 * It is a separate advice, registered only when {@code jakarta.persistence.OptimisticLockException} is on the
 * classpath, because the exception class named in {@code @ExceptionHandler} is loaded when the advice is introspected.
 * </p>
 *
 * {@snippet :
 *
 * ResponseEntity<Object> conflict = new JpaOptimisticLockAdvice().handleOptimisticLockException(exception);
 * }
 *
 * @author Malcolm Rozé
 * @see    ControllerExceptionHandler
 * @since  0.9.0
 */
@RestControllerAdvice
public class JpaOptimisticLockAdvice {

    /**
     * Answers an optimistic-lock failure with a 409 problem body identifying the stale entity.
     *
     * @param  ex the exception thrown by the persistence layer.
     * @return    a 409 Conflict response carrying an RFC 9457 problem-detail body.
     */
    @ExceptionHandler(OptimisticLockException.class)
    public ResponseEntity<Object> handleOptimisticLockException(final OptimisticLockException ex) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
            "The entity was modified by a concurrent request" + " — reload, re-apply the change, and retry");
        problem.setTitle("Optimistic lock failure");

        return ResponseEntity.status(HttpStatus.CONFLICT).contentType(MediaType.APPLICATION_PROBLEM_JSON).body(problem);
    }
}
