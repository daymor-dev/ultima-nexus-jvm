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

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;

import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.CallBlockingException;

/**
 * Builds the RFC 9457 problem detail a web stack answers an exceeded call-time bound with.
 *
 * <p>
 * Shared by the servlet and the reactive stack. The answer is {@code 504 Gateway Timeout} with the stable
 * {@code code} property {@code call_timeout}, an {@code awaited} property naming what the server waited for and a
 * {@code limitMillis} property with the limit that passed. The body carries no stack, no property name and no
 * exception text.
 * </p>
 *
 * {@snippet :
 *
 * ProblemDetail problem = CallBlockingProblems.timedOut(timeout);
 * }
 *
 * @author Malcolm Rozé
 * @see    CallBlockingException
 * @since  0.9.0
 */
public final class CallBlockingProblems {

    /** The {@code code} property of an exceeded call-time bound. */
    public static final String TIMEOUT_CODE = "call_timeout";

    /** The property naming what was awaited. */
    public static final String AWAITED_PROPERTY = "awaited";

    /** The property carrying the limit in milliseconds. */
    public static final String LIMIT_PROPERTY = "limitMillis";

    private CallBlockingProblems() {

        // Not instantiable
    }

    /**
     * The problem answering a wait that ran out.
     *
     * {@snippet :
     *
     * ProblemDetail problem = CallBlockingProblems.timedOut(timeout);
     * }
     *
     * @param  timeout the failure a blocking bridge raised.
     * @return         the {@code 504} problem with {@code code}, {@code awaited} and {@code limitMillis}.
     */
    public static ProblemDetail timedOut(final CallBlockingException timeout) {

        final long limit = timeout.limit().toMillis();
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.GATEWAY_TIMEOUT,
            "Gave up waiting for " + timeout.what() + ": no answer within " + limit + "ms.");
        problem.setTitle("The call timed out");
        problem.setProperty("code", TIMEOUT_CODE);
        problem.setProperty(AWAITED_PROPERTY, timeout.what());
        problem.setProperty(LIMIT_PROPERTY, limit);

        return problem;
    }
}
