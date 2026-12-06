/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException;

/**
 * Answers an exceeded call-time bound with {@code 504} on the servlet and the reactive stack alike.
 *
 * <p>
 * Ordered first so the catch-all handler of the global exception handler does not turn the timeout (an
 * {@link IllegalStateException}) into a {@code 500}; see {@link CallBlockingProblems}.
 * </p>
 *
 * {@snippet :
 *
 * ResponseEntity<ProblemDetail> answer = new CallBlockingAdvice().timedOut(timeout);
 * }
 *
 * @author Malcolm Rozé
 * @see    CallBlockingProblems
 * @since  0.9.0
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CallBlockingAdvice {

    /**
     * Maps a blocking bridge that gave up waiting to {@code 504}.
     *
     * {@snippet :
     *
     * ResponseEntity<ProblemDetail> answer = advice.timedOut(timeout);
     * }
     *
     * @param  timeout the failure a blocking bridge raised.
     * @return         the {@code 504} answer with the {@code call_timeout} problem.
     */
    @ExceptionHandler(CallBlockingException.class)
    public ResponseEntity<ProblemDetail> timedOut(final CallBlockingException timeout) {

        return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(CallBlockingProblems.timedOut(timeout));
    }
}
