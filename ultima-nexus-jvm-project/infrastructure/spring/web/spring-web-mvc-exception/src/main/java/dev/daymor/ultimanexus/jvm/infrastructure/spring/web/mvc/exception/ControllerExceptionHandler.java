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

import java.net.URI;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationOverloadedException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationTimedOutException;
import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.BaseControllerExceptionHandler;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.UnhandledFailureProblems;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

/**
 * Spring MVC global exception handler that converts
 * {@link BaseException} subclasses and bean-validation rejections
 * into RFC 9457 problem-detail responses.
 *
 * <p>
 * {@code ControllerExceptionHandler} extends
 * {@link ResponseEntityExceptionHandler} and implements
 * {@link BaseControllerExceptionHandler}. It is auto-registered via
 * {@code @RestControllerAdvice} and handles all
 * {@link BaseException} subclasses automatically. Bean-validation
 * rejections — {@link MethodArgumentNotValidException} on
 * request bodies validated through {@code @Valid} or {@code @Validated}
 * and {@link HandlerMethodValidationException} on constrained
 * path/query/header parameters — are routed through
 * {@link ValidationProblemDetailFactory} which adds a per-field
 * {@code errors} extension to the response body.
 * </p>
 *
 * <p>
 * JPA's {@code OptimisticLockException} is mapped to 409 by
 * {@link JpaOptimisticLockAdvice}, kept apart so an application with no
 * JPA on its classpath never loads a JPA type from this handler.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestControllerAdvice
public class ControllerExceptionHandler extends ResponseEntityExceptionHandler
    implements BaseControllerExceptionHandler {

    /** HTTP 422 Unprocessable Entity — Spring 7 deprecated the {@code HttpStatus} enum constant. */
    private static final int HTTP_UNPROCESSABLE_ENTITY = 422;

    /**
     * Records the exceptions the catch-all hides from the response.
     * Declared rather than reusing the inherited {@code logger}, which is Apache Commons Logging:
     * using it would make this module depend on that API instead of the project's own.
     */
    private static final Logger LOGGER = LoggerFactory.getLogger(ControllerExceptionHandler.class);

    /** Factory that builds RFC 9457 problem-detail bodies for validation rejections. */
    private final ValidationProblemDetailFactory validationProblemDetailFactory;

    /**
     * Creates a handler backed by the supplied validation-problem
     * factory. The factory is injected by the auto-configuration;
     * pass
     * {@code new ValidationProblemDetailFactory(new ProblemTypeResolver(ErrorResponseProperties.DEFAULTS))}
     * directly when wiring the handler outside Spring.
     *
     * @param validationProblemDetailFactory the factory; must not
     *                                       be {@code null}.
     */
    public ControllerExceptionHandler(final ValidationProblemDetailFactory validationProblemDetailFactory) {

        super();
        this.validationProblemDetailFactory = validationProblemDetailFactory;
    }

    /**
     * Answers anything no other handler claimed with a safe message.
     *
     * <p>
     * The last line of the guarantee that a caller never reads an internal
     * detail. Without it an unhandled failure — a null dereference, a driver
     * refusal, a bug — reaches the container's default handler, whose body
     * carries the exception's own message; a browser frontend then renders it,
     * and whoever is looking at the screen learns the shape of the stack.
     * </p>
     *
     * <p>
     * The real exception is logged in full at {@code ERROR} with the request
     * that caused it, so nothing is lost: this hides the detail from the
     * response, not from the operator. Handlers for known failures are matched
     * first — Spring dispatches to the most specific handler — so this only
     * ever sees what nobody classified, which is exactly the set that has no
     * safe message of its own.
     * </p>
     *
     * <p>
     * An exception whose class carries {@code @ErrorMapping} is answered first, with the status, code and wording the
     * annotation names; no handler of the application is needed for it.
     * </p>
     *
     * <p>
     * A missing tenant anywhere in the cause chain answers {@code 400}
     * ({@code tenant_required}) like the bare refusal: a transaction manager
     * opening a tenant-scoped JPA session reports it wrapped in its own
     * exception.
     * </p>
     *
     * <p>
     * Two failures are still told apart here, because each can arrive wrapped
     * in any exception type: a store refusal, answered by its SQLSTATE, and a
     * failed outbound HTTP call, answered {@code 502 Bad Gateway} — the request
     * was sound, a service it depends on was not. Both carry only the
     * framework's safe wording.
     * </p>
     *
     * @param  ex      the unhandled exception.
     * @param  request the originating web request.
     * @return         a 400, 409 or 502 response for a classified failure,
     *                 otherwise a 500; each carries a problem detail that
     *                 names nothing internal.
     */
    @ExceptionHandler(Exception.class)
    @Nullable
    public ResponseEntity<Object> handleUnexpectedException(final Exception ex, final WebRequest request) {

        final BaseException refusal = UnhandledFailureProblems.wrappedRefusal(ex).orElse(null);

        if (refusal != null) {

            return handleBaseException(refusal, request);
        }
        return answerUnexpected(ex, request);
    }

    private ResponseEntity<Object> answerUnexpected(final Exception ex, final WebRequest request) {

        final ProblemDetail mapped = UnhandledFailureProblems.mapped(ex).orElse(null);

        if (mapped != null) {

            return handleExceptionInternal(ex, mapped, new HttpHeaders(), HttpStatusCode.valueOf(mapped.getStatus()),
                request);
        }
        // A store refusal can arrive untranslated -- a generated adapter flushing through the
        // EntityManager raises Hibernate's own exception -- so the SQLSTATE in its causes decides it here too.
        final ProblemDetail classified = UnhandledFailureProblems.classify(ex).orElse(null);

        if (classified != null) {

            return answerClassifiedFailure(ex, classified, request);
        }

        if (LOGGER.isErrorEnabled()) {

            LOGGER.error("Unhandled failure answering {}", request.getDescription(false), ex);
        }

        final ProblemDetail problem
            = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, SafeMessage.UNEXPECTED);
        problem.setTitle(SafeMessage.UNEXPECTED_CODE);

        return handleExceptionInternal(ex, problem, new HttpHeaders(), HttpStatus.INTERNAL_SERVER_ERROR, request);
    }

    @Override
    @Nullable
    public ResponseEntity<Object> handleException(
        final Exception ex, @Nullable final Object body, final HttpHeaders headers, final HttpStatusCode statusCode,
        final WebRequest request) {

        return handleExceptionInternal(ex, body, headers, statusCode, request);
    }

    /**
     * Maps a unique-constraint violation to {@code 409 Conflict}.
     *
     * <p>
     * A duplicate key means the request conflicts with a row that already
     * exists, which is a statement about the request rather than a server
     * fault: unhandled it surfaced as {@code 500}, telling the caller to retry
     * something that can never succeed. The constraint name and the SQL are
     * deliberately left out of the body — they describe the schema, not
     * anything the caller can act on, and naming them tells an unauthenticated
     * caller which values are already taken.
     * </p>
     *
     * @param  ex      the violation raised by the persistence layer.
     * @param  request the originating web request.
     * @return         a 409 Conflict response carrying an RFC 9457
     *                 problem-detail body.
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public
        ResponseEntity<Object> handleDuplicateKeyException(final DuplicateKeyException ex, final WebRequest request) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, SafeMessage.DUPLICATE_KEY);
        problem.setTitle(SafeMessage.DUPLICATE_KEY_TITLE);

        return handleExceptionInternal(ex, problem, new HttpHeaders(), HttpStatus.CONFLICT, request);
    }

    /**
     * Maps a write the store refused for a missing value to {@code 400 Bad
     * Request}.
     *
     * <p>
     * A create endpoint validates the fields a client must supply before the
     * write, so this answers the writes that reach the store without one — a
     * transport that validates no body, or a field no validation covers. The
     * request left the value out, so it is a client error; answering
     * {@code 500} would tell the caller to retry a write that can never
     * succeed. A value a check constraint does not allow answers {@code 400}
     * too; a repeated unique value answers {@code 409} like
     * {@link #handleDuplicateKeyException(DuplicateKeyException, WebRequest)},
     * and so does a broken reference between records. The column, constraint
     * and SQL stay out of the body, and the failure is logged, since a missing
     * value the server should have set is a server defect only the log
     * reveals. Any other integrity failure is not classified and falls
     * through to the generic {@code 500}.
     * </p>
     *
     * @param  ex      the violation raised by the persistence layer.
     * @param  request the originating web request.
     * @return         a 400 or 409 response carrying an RFC 9457
     *                 problem-detail body, or the generic 500.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Object> handleDataIntegrityViolationException(
        final DataIntegrityViolationException ex, final WebRequest request) {

        return handleUnexpectedException(ex, request);
    }

    private ResponseEntity<Object> answerClassifiedFailure(
        final Exception ex, final ProblemDetail problem, final WebRequest request) {

        if (LOGGER.isWarnEnabled()) {

            LOGGER.warn("Answered {} with {}: {}", request.getDescription(false), problem.getStatus(),
                problem.getTitle(), ex);
        }
        return handleExceptionInternal(ex, problem, new HttpHeaders(), HttpStatusCode.valueOf(problem.getStatus()),
            request);
    }

    /**
     * Maps a shed call to {@code 503 Service Unavailable} with a
     * {@code Retry-After} hint.
     *
     * <p>
     * Shedding means the operation is saturated right now, not that the request
     * was wrong — so the response is retryable and advertises how long to wait.
     * The policy name is deliberately omitted from the body: it is internal
     * capacity configuration, not something a caller can act on.
     * </p>
     *
     * @param  ex      the shed signal.
     * @param  request the originating web request.
     * @return         a 503 response carrying an RFC 9457 problem-detail body.
     */
    @ExceptionHandler(OperationOverloadedException.class)
    public ResponseEntity<Object> handleOperationOverloadedException(
        final OperationOverloadedException ex, final WebRequest request) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
            "The service is at capacity for this operation — retry shortly");
        problem.setTitle("Operation temporarily unavailable");
        final HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds(ex)));

        return handleExceptionInternal(ex, problem, headers, HttpStatus.SERVICE_UNAVAILABLE, request);
    }

    private static long retryAfterSeconds(final OperationOverloadedException ex) {

        return Math.max(1L, ex.getRetryAfter().toSeconds());
    }

    /**
     * Maps a call abandoned at its budget to {@code 504 Gateway Timeout}.
     *
     * <p>
     * The operation was admitted but outran the time it was given, which is a
     * different signal from saturation: the caller's work may still be in
     * flight downstream, so a distinct status keeps the two apart in logs and
     * dashboards.
     * </p>
     *
     * @param  ex      the timeout signal.
     * @param  request the originating web request.
     * @return         a 504 response carrying an RFC 9457 problem-detail body.
     */
    @ExceptionHandler(OperationTimedOutException.class)
    public ResponseEntity<Object> handleOperationTimedOutException(
        final OperationTimedOutException ex, final WebRequest request) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.GATEWAY_TIMEOUT,
            "The operation exceeded the time budget allowed for it");
        problem.setTitle("Operation timed out");

        return handleExceptionInternal(ex, problem, new HttpHeaders(), HttpStatus.GATEWAY_TIMEOUT, request);
    }

    @Override
    @Nullable
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
        final MethodArgumentNotValidException ex, final HttpHeaders headers, final HttpStatusCode status,
        final WebRequest request) {

        final ProblemDetail problem = validationProblemDetailFactory.forBodyValidation(ex.getBindingResult());
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    @Override
    @Nullable
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
        final HandlerMethodValidationException ex, final HttpHeaders headers, final HttpStatusCode status,
        final WebRequest request) {

        final ProblemDetail problem = validationProblemDetailFactory.forParameterValidation(ex);
        return handleExceptionInternal(ex, problem, headers, status, request);
    }

    /**
     * Maps Jackson deserialisation failures rooted in
     * {@link IllegalArgumentException} to HTTP 422 — surfacing
     * NONE-mode (no DTO mapper) domain invariants on the
     * request-body class's canonical constructor with the same
     * status as the SINGLE / SPLIT-mode paths. Failures with a
     * different root cause (malformed JSON, unknown property)
     * delegate to Spring's default HTTP 400.
     *
     * @param  ex      the deserialisation failure.
     * @param  headers the response headers Spring proposed.
     * @param  status  the response status Spring proposed (400).
     * @param  request the originating web request.
     * @return         the 422 response when the root cause is
     *                 {@code IllegalArgumentException}, the
     *                 400 default otherwise.
     */
    @Override
    @Nullable
    protected ResponseEntity<Object> handleHttpMessageNotReadable(
        final HttpMessageNotReadableException ex, final HttpHeaders headers, final HttpStatusCode status,
        final WebRequest request) {

        final BaseException refused = findCause(ex, BaseException.class);

        if (refused != null) {

            return handleBaseException(refused, request);
        }
        final IllegalArgumentException invariant = findCause(ex, IllegalArgumentException.class);

        if (invariant == null) {

            return super.handleHttpMessageNotReadable(ex, headers, status, request);
        }
        final HttpStatusCode unprocessable = HttpStatusCode.valueOf(HTTP_UNPROCESSABLE_ENTITY);
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(unprocessable, invariant.getMessage());
        problem.setTitle(DomainInvariantException.DOMAIN_INVARIANT_CODE);
        return handleExceptionInternal(ex, problem, headers, unprocessable, request);
    }

    /**
     * Augments the inherited {@link BaseException} → problem-detail
     * dispatch with the configured RFC 9457 {@code type} URI when
     * the thrown exception's class carries a {@code @ProblemType}
     * annotation (and a base URI is configured). Without this
     * override the {@code type} member would never appear on
     * non-validation problem-detail bodies even when the resolver
     * could compose one.
     *
     * @param  ex      the {@link BaseException} thrown by an input
     *                 adapter.
     * @param  request the originating web request.
     * @return         the problem-detail response, with
     *                 {@code type} when resolvable.
     */
    @Override
    @Nullable
    public ResponseEntity<Object> handleBaseException(final BaseException ex, final WebRequest request) {

        final ErrorResponseException adapted = adaptBaseException(ex);
        final URI typeUri = validationProblemDetailFactory.getTypeResolver().resolve(ex.getClass());

        if (typeUri != null) {

            adapted.getBody().setType(typeUri);
        }
        return handleException(adapted, adapted.getBody(), adapted.getHeaders(), adapted.getStatusCode(), request);
    }

    @Nullable
    private static <T extends Throwable> T findCause(final Throwable ex, final Class<T> type) {

        Throwable cause = ex.getCause();

        while (cause != null) {

            if (type.isInstance(cause)) {

                return type.cast(cause);
            }
            cause = cause.getCause();
        }
        return null;
    }
}
