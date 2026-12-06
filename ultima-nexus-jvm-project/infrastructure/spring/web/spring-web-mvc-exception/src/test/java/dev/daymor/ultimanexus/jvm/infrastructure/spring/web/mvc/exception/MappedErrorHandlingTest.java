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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.ServletWebRequest;

import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.application.exception.ErrorMapping;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves the servlet handler answers an exception class carrying {@link ErrorMapping} with the mapped status, code and
 * wording, without a hand-written handler and without the exception's own message.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MappedErrorHandlingTest {

    /** The status of the plain exception's mapping. */
    private static final int UNPROCESSABLE = 422;

    /** The status of the framework exception's mapping. */
    private static final int CONFLICT = 409;

    /** The code of the plain exception's mapping. */
    private static final String CODE = "no_matching_tracks";

    /** The wording of the plain exception's mapping. */
    private static final String WORDING = "No tracks matched.";

    /** What the plain exception carries and must not leak. */
    private static final String INTERNAL = "jdbc:postgresql://db-3/tracks refused";

    /** What the refusal tells the caller. */
    private static final String REFUSAL = "The last administrator cannot be deleted.";

    /** The code of the framework exception's mapping. */
    private static final String LAST_ADMIN = "last_administrator";

    /** The handler under test. */
    private final ControllerExceptionHandler handler = new ControllerExceptionHandler(
        new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS)));

    /** The request. */
    private final ServletWebRequest request = new ServletWebRequest(new MockHttpServletRequest());

    @Test
    void shouldAnswerTheMappedProblemWhenPlainExceptionReachesTheCatchAll() {

        final ResponseEntity<Object> response = handler.handleUnexpectedException(new NoMatch(), request);

        final ProblemDetail problem = (ProblemDetail) response.getBody();
        assertThat(response.getStatusCode().value()).isEqualTo(UNPROCESSABLE);
        assertThat(problem.getTitle()).isEqualTo(CODE);
        assertThat(problem.getDetail()).isEqualTo(WORDING).doesNotContain("jdbc");
    }

    @Test
    void shouldAnswerTheMappedStatusAndCodeWhenFrameworkExceptionIsMapped() {

        final ResponseEntity<Object> response = handler.handleBaseException(new Refused(), request);

        final ProblemDetail problem = (ProblemDetail) response.getBody();
        assertThat(response.getStatusCode().value()).isEqualTo(CONFLICT);
        assertThat(problem.getTitle()).isEqualTo(LAST_ADMIN);
        assertThat(problem.getProperties()).containsEntry("code", LAST_ADMIN);
        assertThat(problem.getDetail()).isEqualTo(REFUSAL);
    }

    @ErrorMapping(status = UNPROCESSABLE, code = CODE, message = WORDING)
    private static final class NoMatch extends RuntimeException {

        private static final long serialVersionUID = 1L;

        NoMatch() {

            super(INTERNAL);
        }
    }

    @ErrorMapping(status = CONFLICT, code = LAST_ADMIN)
    private static final class Refused extends BaseException {

        private static final long serialVersionUID = 1L;

        Refused() {

            super("ignored", REFUSAL);
        }
    }
}
