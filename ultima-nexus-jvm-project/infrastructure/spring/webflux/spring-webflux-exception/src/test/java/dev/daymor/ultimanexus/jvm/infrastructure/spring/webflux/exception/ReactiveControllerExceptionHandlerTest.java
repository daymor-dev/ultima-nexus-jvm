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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.exception;

import java.time.Duration;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.junit.jupiter.api.Test;
import org.springframework.core.MethodParameter;
import org.springframework.core.codec.DecodingException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationOverloadedException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationTimedOutException;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ErrorResponseProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ProblemTypeResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the inbound-resilience mappings on
 * {@link ReactiveControllerExceptionHandler}.
 *
 * <p>
 * The resilience failures do not extend the framework's application-exception
 * hierarchy, so they are not covered by this advice's {@code BaseException}
 * mapping. Without the dedicated handlers a shed reactive call would answer a
 * generic {@code 500} and carry no {@code Retry-After} — these tests pin the
 * status and the header that make the refusal actionable.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveControllerExceptionHandlerTest {

    /** The policy the failures under test name. */
    private static final String POLICY = "checkout";

    /** Object-name used to construct the test BindingResult. */
    private static final String TARGET_NAME = "track";

    /** Name of the field the synthetic rejection names. */
    private static final String FIELD = "title";

    /** Name of the field the write guard refuses. */
    private static final String SALARY = "salary";

    /** Message of a decode failure that carries no framework refusal. */
    private static final String UNREADABLE = "not a number";

    /** Message of the violated domain invariant. */
    private static final String INVARIANT = "weight must be positive";

    /** The status a violated invariant answers with. */
    private static final int UNPROCESSABLE = 422;

    /** The handler under test. */
    private final ReactiveControllerExceptionHandler handler = new ReactiveControllerExceptionHandler(
        new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS)));

    @Test
    void shouldNameTheRefusedFieldWhenTheBodyDecodeWasRefusedByTheWriteGuard() {

        final ServerWebInputException unreadable = unreadableBecauseOf(new RestrictedFieldWriteException(SALARY));

        final ResponseEntity<Object> response = handler.handleServerWebInputException(unreadable);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        final ProblemDetail problem = (ProblemDetail) response.getBody();
        assertThat(problem.getDetail()).contains(SALARY);
        assertThat(problem.getTitle()).isEqualTo(RestrictedFieldWriteException.RESTRICTED_FIELD_WRITE_CODE);
    }

    @Test
    void shouldKeepTheGenericBadRequestWhenTheDecodeFailureHasNoFrameworkCause() {

        final ServerWebInputException unreadable = unreadableBecauseOf(new IllegalStateException(UNREADABLE));

        final ResponseEntity<Object> response = handler.handleServerWebInputException(unreadable);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(((ProblemDetail) response.getBody()).getDetail()).doesNotContain(UNREADABLE);
    }

    @Test
    void shouldAnswerUnprocessableEntityWhenDomainInvariantFailedDuringDecode() {

        final ServerWebInputException unreadable = unreadableBecauseOf(new IllegalArgumentException(INVARIANT));

        final ResponseEntity<Object> response = handler.handleServerWebInputException(unreadable);

        assertThat(response.getStatusCode().value()).isEqualTo(UNPROCESSABLE);
        final ProblemDetail problem = (ProblemDetail) response.getBody();
        assertThat(problem.getStatus()).isEqualTo(UNPROCESSABLE);
        assertThat(problem.getDetail()).isEqualTo(INVARIANT);
        assertThat(problem.getTitle()).isEqualTo(DomainInvariantException.DOMAIN_INVARIANT_CODE);
    }

    @Test
    void shouldPreferTheFrameworkRefusalOverAnInvariantInTheSameChain() {

        final ServerWebInputException unreadable
            = unreadableBecauseOf(new IllegalArgumentException("outer", new RestrictedFieldWriteException(SALARY)));

        assertThat(handler.handleServerWebInputException(unreadable).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private static ServerWebInputException unreadableBecauseOf(final Throwable cause) {

        return new ServerWebInputException("Failed to read HTTP message", null,
            new DecodingException("JSON decoding error", cause));
    }

    @Test
    void shouldHideAnUnhandledFailuresOwnWordsFromTheCaller() {

        final Exception leaky = new IllegalStateException(
            "could not execute statement; SQL [insert into track]; constraint [uk_track_title]");

        final ResponseEntity<Object> response = handler.handleUnexpectedException(leaky);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isInstanceOf(ProblemDetail.class);
        assertThat(((ProblemDetail) response.getBody()).getDetail())
            .as("a caller must never read the schema back out of an error")
            .isEqualTo(SafeMessage.UNEXPECTED)
            .doesNotContain("SQL")
            .doesNotContain("constraint")
            .doesNotContain(TARGET_NAME);
    }

    @Test
    void shouldAnswerEvenWhenTheFailureCarriesNoMessage() {

        final ResponseEntity<Object> response = handler.handleUnexpectedException(new NullPointerException());

        assertThat(((ProblemDetail) response.getBody()).getDetail())
            .as("a null message must not become a blank or null body")
            .isEqualTo(SafeMessage.UNEXPECTED);
    }

    @Test
    void shouldMapTheShedCallToServiceUnavailable() {

        final OperationOverloadedException shed = new OperationOverloadedException(POLICY, Duration.ofSeconds(2));

        final ResponseEntity<Object> response = handler.handleOperationOverloadedException(shed);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }

    @Test
    void shouldTellTheShedCallerWhenToRetry() {

        final OperationOverloadedException shed = new OperationOverloadedException(POLICY, Duration.ofSeconds(2));

        final ResponseEntity<Object> response = handler.handleOperationOverloadedException(shed);

        assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("2");
    }

    @Test
    void shouldNeverAdviseRetryingImmediatelyWhenTheWaitRoundsToZero() {

        // A sub-second wait truncates to 0s, and "Retry-After: 0" invites the
        // retry storm the bound exists to prevent.
        final OperationOverloadedException shed = new OperationOverloadedException(POLICY, Duration.ofMillis(20));

        final ResponseEntity<Object> response = handler.handleOperationOverloadedException(shed);

        assertThat(response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER)).isEqualTo("1");
    }

    @Test
    void shouldMapTheTimedOutCallToGatewayTimeout() {

        final OperationTimedOutException timedOut = new OperationTimedOutException(POLICY, Duration.ofSeconds(5));

        final ResponseEntity<Object> response = handler.handleOperationTimedOutException(timedOut);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
    }

    @Test
    void shouldDistinguishTheShedCallFromTheTimedOutOne() {

        final ResponseEntity<Object> shed = handler
            .handleOperationOverloadedException(new OperationOverloadedException(POLICY, Duration.ofSeconds(1)));
        final ResponseEntity<Object> timedOut
            = handler.handleOperationTimedOutException(new OperationTimedOutException(POLICY, Duration.ofSeconds(5)));

        assertThat(shed.getStatusCode()).isNotEqualTo(timedOut.getStatusCode());
    }

    @Test
    void shouldNameTheRejectedFieldWhenBodyValidationFails() {

        // Before: WebExchangeBindException fell to the ResponseStatusException arm it also extends,
        // so a form was told "something went wrong" with no field named and nothing to highlight.
        final BindingResult bindingResult = new BeanPropertyBindingResult(new TrackRequest(""), TARGET_NAME);
        bindingResult.addError(new FieldError(TARGET_NAME, FIELD, "must not be blank"));

        final ResponseEntity<Object> response
            = handler.handleWebExchangeBindException(new WebExchangeBindException(parameter(), bindingResult));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);

        final ProblemDetail problem = (ProblemDetail) response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.getTitle()).isEqualTo("Validation Failed");
        assertThat(problem.getProperties()).containsKey(ValidationProblemDetailFactory.ERRORS_PROPERTY);
        assertThat(problem.getProperties().get(ValidationProblemDetailFactory.ERRORS_PROPERTY).toString())
            .as("the offending field must be named so a form can point at it")
            .contains(FIELD);
    }

    @Test
    void shouldTellTheCallerThatTheResourceWasNotFound() {

        // Before: every status was answered with "Something went wrong", so a 404 reported that the
        // server had no idea what happened — and that sentence was the typed client's only diagnostic.
        final ResponseEntity<Object> response
            = handler.handleResponseStatusException(new ResponseStatusException(HttpStatus.NOT_FOUND, "no such file"));

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);

        final ProblemDetail problem = (ProblemDetail) response.getBody();
        assertThat(problem).isNotNull();
        assertThat(problem.getDetail()).isEqualTo(SafeMessage.NOT_FOUND);
        assertThat(problem.getTitle()).isEqualTo(SafeMessage.NOT_FOUND_CODE);
    }

    @Test
    void shouldNotCopyTheReasonPhraseIntoTheBody() {

        final ResponseEntity<Object> response = handler.handleResponseStatusException(
            new ResponseStatusException(HttpStatus.FORBIDDEN, "user 42 lacks ROLE_ADMIN on table account"));

        assertThat(((ProblemDetail) response.getBody()).getDetail())
            .as("the reason phrase is developer-facing and may name internals")
            .isEqualTo(SafeMessage.FORBIDDEN)
            .doesNotContain("account")
            .doesNotContain("ROLE_ADMIN");
    }

    @Test
    void shouldKeepTheGenericBodyForServerFaults() {

        final ResponseEntity<Object> response = handler
            .handleResponseStatusException(new ResponseStatusException(HttpStatus.BAD_GATEWAY, "upstream refused"));

        assertThat(((ProblemDetail) response.getBody()).getDetail())
            .as("a 5xx has nothing safe to add beyond the generic message")
            .isEqualTo(SafeMessage.UNEXPECTED);
    }

    private static MethodParameter parameter() {

        try {

            return new MethodParameter(
                ReactiveControllerExceptionHandlerTest.class.getDeclaredMethod("handle", TrackRequest.class), 0);
        } catch (final NoSuchMethodException ex) {

            throw new AssertionError("handle method missing", ex);
        }
    }

    @SuppressFBWarnings(
        value = "UPM_UNCALLED_PRIVATE_METHOD",
        justification = "Reflection-only target used to manufacture a MethodParameter for the tests")
    @SuppressWarnings("unused")
    private void handle(final TrackRequest body) {

        // Reflection-only target used to manufacture a MethodParameter for the tests.
    }

    private record TrackRequest(String title) {}
}
