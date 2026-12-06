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

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.method.MethodValidationResult;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;

import dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebAdapterException;
import dev.daymor.ultimanexus.jvm.adapter.input.web.exception.WebException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationOverloadedException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationTimedOutException;
import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.SpringBaseWebAdapterException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.UnhandledFailureProblems;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception.ValidationProblemDetailFactory;

/**
 * Reactive Spring WebFlux global exception handler that converts the
 * framework's {@link BaseException} subclasses into RFC 9457 problem-detail
 * responses with the correct HTTP status.
 *
 * <p>
 * The WebFlux peer of the blocking {@code ControllerExceptionHandler}. The
 * blocking handler extends the Servlet-only
 * {@code ResponseEntityExceptionHandler}, so it never loads on a reactive
 * classpath; without a reactive equivalent a {@link BaseException} thrown from
 * a reactive controller — for example the {@code TransitionRejectedException}
 * a refused lifecycle transition raises — surfaces as a generic
 * {@code 500 Server Error} instead of its mapped status. This advice closes
 * that gap: it adapts the exception through
 * {@link SpringBaseWebAdapterException}, which carries the status the
 * framework maps the exception to (for instance {@code 409 Conflict} for a
 * rejected transition) and an {@code application/problem+json} body, and
 * returns it as a {@link ResponseEntity}. {@code @RestControllerAdvice} and an
 * {@code @ExceptionHandler} returning a {@code ResponseEntity} are both
 * supported on the WebFlux stack.
 * </p>
 *
 * <p>
 * The inbound-resilience failures are mapped here too. They do not extend
 * {@link BaseException} — they originate in the neutral resilience contract
 * rather than the application exception hierarchy — so the mapping above would
 * not reach them, and a shed reactive call would answer a generic
 * {@code 500 Server Error} with no {@code Retry-After} for the caller to back
 * off on. A saturated bound reports {@code 503} with that header; an admitted
 * call that outran its budget reports {@code 504}.
 * </p>
 *
 * {@snippet :
 *
 * // Registered automatically; a refused transition becomes a 409 problem detail:
 * // POST /shipments/{id}/ship -> 409 Conflict, application/problem+json
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestControllerAdvice
@SuppressWarnings({
    "PMD.TooManyMethods", "PMD.CouplingBetweenObjects"
})
public class ReactiveControllerExceptionHandler {

    /** The status a violated domain invariant is answered with, as on the servlet stack. */
    private static final int HTTP_UNPROCESSABLE_ENTITY = 422;

    /** Records the exceptions the catch-all hides from the response. */
    private static final Logger LOGGER = LoggerFactory.getLogger(ReactiveControllerExceptionHandler.class);

    /** Builds the field-level body a rejected request answers with. */
    private final ValidationProblemDetailFactory validationProblemDetailFactory;

    /**
     * Creates the advice with the factory that renders validation
     * rejections.
     *
     * @param validationProblemDetailFactory the shared factory building the
     *                                       {@code errors} extension; the
     *                                       same type the servlet handler
     *                                       uses, so a rejected field reads
     *                                       identically on either stack.
     */
    public ReactiveControllerExceptionHandler(final ValidationProblemDetailFactory validationProblemDetailFactory) {

        this.validationProblemDetailFactory = validationProblemDetailFactory;
    }

    /**
     * Answers anything no other handler claimed with a safe message.
     *
     * <p>
     * The last line of the guarantee that a caller never reads an internal
     * detail. Without it an unhandled failure — a null dereference, a driver
     * refusal, a bug — reaches the container's default handler, whose body
     * carries the exception's own message; a browser frontend then renders it.
     * </p>
     *
     * <p>
     * The real exception is logged in full at {@code ERROR}, so this hides the
     * detail from the response, not from the operator. Handlers for known
     * failures are matched first, so this only ever sees what nobody
     * classified — exactly the set with no safe message of its own.
     * </p>
     *
     * <p>
     * A missing tenant anywhere in the cause chain answers {@code 400}
     * ({@code tenant_required}): a transaction manager opening a tenant-scoped
     * JPA session reports it wrapped in its own exception.
     * </p>
     *
     * <p>
     * Two failures are still told apart here, because each can arrive wrapped
     * in any exception type: a store refusal, answered by its SQLSTATE, and a
     * failed outbound HTTP call, answered {@code 502 Bad Gateway} — the request
     * was sound, a service it depends on was not.
     * </p>
     *
     * @param  exception the unhandled exception.
     * @return           a {@code 400}, {@code 409} or {@code 502} response for
     *                   a classified failure, otherwise a {@code 500}; each
     *                   carries a problem detail that names nothing internal.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<Object> handleUnexpectedException(final Exception exception) {

        final BaseException refusal = UnhandledFailureProblems.wrappedRefusal(exception).orElse(null);

        if (refusal != null) {

            return handleBaseException(refusal);
        }
        return answerUnexpected(exception);
    }

    private ResponseEntity<Object> answerUnexpected(final Exception exception) {

        final ProblemDetail mapped = UnhandledFailureProblems.mapped(exception).orElse(null);

        if (mapped != null) {

            return ResponseEntity.status(mapped.getStatus()).body(mapped);
        }
        // A store refusal can arrive untranslated, so the SQLSTATE in its causes decides it here too.
        final ProblemDetail classified = UnhandledFailureProblems.classify(exception, StoreSqlStates::of).orElse(null);

        if (classified != null) {

            return answerClassifiedFailure(exception, classified);
        }

        if (LOGGER.isErrorEnabled()) {

            LOGGER.error("Unhandled failure answering a reactive request", exception);
        }
        final ProblemDetail problem
            = ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, SafeMessage.UNEXPECTED);
        problem.setTitle(SafeMessage.UNEXPECTED_CODE);

        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
    }

    /**
     * Answers with the status a {@link ResponseStatusException} already carries.
     *
     * <p>
     * The servlet peer inherits this from {@code ResponseEntityExceptionHandler},
     * which is servlet-coupled and cannot be extended here — so without this method
     * the catch-all above claimed every one of them and answered {@code 500}. A
     * {@code 404} raised by a controller that cannot find what was asked for then
     * reached the caller as a server error, and was logged as an unhandled failure
     * while being the most deliberately handled failure there is.
     * </p>
     *
     * <p>
     * The reason phrase is not copied into the body: it is developer-facing text and
     * may name internals, which is the same reason the catch-all substitutes a safe
     * message. The status is the answer; the detail stays generic.
     * </p>
     *
     * @param  exception the exception carrying the status to answer with.
     * @return           a response with that status and a problem-detail body.
     */
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<Object> handleResponseStatusException(final ResponseStatusException exception) {

        final HttpStatusCode status = exception.getStatusCode();

        if (LOGGER.isDebugEnabled()) {

            LOGGER.debug("Answering {} raised by a reactive request: {}", status.value(), exception.getReason());
        }
        return ResponseEntity.status(status).body(safeProblem(status));
    }

    /**
     * Builds the caller-safe problem body for a status a caller raised.
     *
     * <p>
     * A status the caller can act on says so: a {@code 404} reports that the
     * resource was not found rather than that the server has no idea what
     * happened. The reason phrase is still never copied — it is
     * developer-facing and may name internals — so the wording comes from
     * the shared {@link SafeMessage} table, which is what keeps the two
     * stacks answering identically.
     * </p>
     *
     * @param  status the status being answered with.
     * @return        the problem detail to send.
     */
    private static ProblemDetail safeProblem(final HttpStatusCode status) {

        final SafeMessage.SafeStatusMessage safe = SafeMessage.forStatus(status.value());

        if (safe == null) {

            final ProblemDetail generic = ProblemDetail.forStatusAndDetail(status, SafeMessage.UNEXPECTED);
            generic.setTitle(SafeMessage.UNEXPECTED_CODE);

            return generic;
        }
        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, safe.detail());
        problem.setTitle(safe.title());

        return problem;
    }

    /**
     * Answers a request body rejected by {@code @Valid} or
     * {@code @Validated} validation with a field-level
     * problem detail.
     *
     * <p>
     * {@link WebExchangeBindException} is the reactive peer of the servlet
     * {@code MethodArgumentNotValidException} and, like it, implements
     * {@code BindingResult} — so the shared factory renders the identical
     * {@code errors} array. Without this handler the exception fell to the
     * {@link ResponseStatusException} arm it also extends, and a form was
     * told only that something went wrong, with no field named: a generated
     * client cannot map that to the input that was refused.
     * </p>
     *
     * <p>
     * It out-ranks the {@link ResponseStatusException} handler because
     * Spring dispatches an {@code @ExceptionHandler} on the most specific
     * matching type, and this one is a subtype.
     * </p>
     *
     * @param  exception the binding failure raised by body validation.
     * @return           a {@code 400} response naming every rejected field.
     */
    @ExceptionHandler(WebExchangeBindException.class)
    public ResponseEntity<Object> handleWebExchangeBindException(final WebExchangeBindException exception) {

        return ResponseEntity.status(exception.getStatusCode())
            .body(validationProblemDetailFactory.forBodyValidation(exception));
    }

    /**
     * Answers a rejected path, query or header parameter with a
     * problem detail naming the parameter.
     *
     * @param  exception the method-validation failure raised by Spring.
     * @return           a {@code 400} response naming every rejected
     *                   parameter.
     */
    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<Object> handleHandlerMethodValidationException(
        final HandlerMethodValidationException exception) {

        final MethodValidationResult result = exception;

        return ResponseEntity.status(exception.getStatusCode())
            .body(validationProblemDetailFactory.forParameterValidation(result));
    }

    /**
     * Answers a body the transport could not read at all with a
     * {@code 400} that names the offending member at {@code DEBUG}.
     *
     * <p>
     * A decode failure — a string where a number belongs, an unknown enum
     * constant — is a statement about the request, so the caller is told the
     * request could not be understood rather than that the server failed.
     * The member that broke the decode stays in the log: it names a type the
     * caller does not own.
     * </p>
     *
     * <p>
     * Declared separately from {@link WebExchangeBindException}, which is
     * also a {@link ServerWebInputException}: that subtype carries field
     * rejections and is handled above, and Spring's most-specific dispatch
     * keeps the two apart.
     * </p>
     *
     * <p>
     * The one exception is a refusal the framework raised while decoding —
     * the restricted-field write guard, for instance. The codec wraps it in
     * its own decoding exception, so the cause chain is searched for a
     * {@link BaseException} and, when one is found, answered exactly as if it
     * had been thrown directly: the same status, code and field naming the
     * servlet handler gives, instead of a generic {@code 400} that leaves the
     * caller guessing which field was refused.
     * </p>
     *
     * <p>
     * A domain invariant violated by the request type's constructor surfaces
     * as an {@link IllegalArgumentException} in the same chain and is answered
     * {@code 422} with the invariant's message, exactly as the servlet handler
     * does, so the two stacks agree on the status and body.
     * </p>
     *
     * @param  exception the input failure raised while reading the request.
     * @return           the mapped response of a framework refusal found in
     *                   the cause chain, a {@code 422} for a violated
     *                   invariant, otherwise a {@code 400} response with a
     *                   safe body.
     */
    @ExceptionHandler(ServerWebInputException.class)
    public ResponseEntity<Object> handleServerWebInputException(final ServerWebInputException exception) {

        final BaseException refusal = findCause(exception, BaseException.class);

        if (refusal != null) {

            return handleBaseException(refusal);
        }
        final IllegalArgumentException invariant = findCause(exception, IllegalArgumentException.class);

        if (invariant != null) {

            final ProblemDetail problem = ProblemDetail
                .forStatusAndDetail(HttpStatusCode.valueOf(HTTP_UNPROCESSABLE_ENTITY), invariant.getMessage());
            problem.setTitle(DomainInvariantException.DOMAIN_INVARIANT_CODE);

            return ResponseEntity.status(HttpStatusCode.valueOf(HTTP_UNPROCESSABLE_ENTITY)).body(problem);
        }

        if (LOGGER.isDebugEnabled()) {

            LOGGER.debug("Could not read a reactive request body: {}", exception.getReason(), exception);
        }
        return ResponseEntity.status(exception.getStatusCode()).body(safeProblem(exception.getStatusCode()));
    }

    /**
     * Maps a thrown {@link BaseException} to a problem-detail response with
     * the status the framework assigns it.
     *
     * @param  exception the framework exception thrown by a reactive
     *                   controller or use case.
     * @return           a {@link ResponseEntity} carrying the mapped status
     *                   and an RFC 9457 problem-detail body.
     */
    @ExceptionHandler(BaseException.class)
    public ResponseEntity<Object> handleBaseException(final BaseException exception) {

        final ErrorResponseException adapted = new SpringBaseWebAdapterException(adaptToWebException(exception));

        // Copied, not adopted: ErrorResponse.getHeaders() returns a read-only wrapper, and the builder
        // keeps whichever instance it is handed — the message writer then throws
        // UnsupportedOperationException setting Content-Length, turning every mapped error into a 500.
        final HttpHeaders headers = new HttpHeaders();
        headers.putAll(adapted.getHeaders());

        return ResponseEntity.status(adapted.getStatusCode()).headers(headers).body(adapted.getBody());
    }

    /**
     * Maps a shed call to {@code 503} with the {@code Retry-After} hint the
     * caller needs to back off.
     *
     * @param  exception the overload raised when no slot could be acquired.
     * @return           a {@link ResponseEntity} carrying {@code 503} and an
     *                   RFC 9457 problem-detail body.
     */
    @ExceptionHandler(OperationOverloadedException.class)
    public ResponseEntity<Object> handleOperationOverloadedException(final OperationOverloadedException exception) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.SERVICE_UNAVAILABLE,
            "The service is at capacity for this operation — retry shortly");
        problem.setTitle("Operation temporarily unavailable");

        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .header(HttpHeaders.RETRY_AFTER, Long.toString(retryAfterSeconds(exception)))
            .body(problem);
    }

    /**
     * Maps a unique-constraint violation to {@code 409 Conflict}.
     *
     * <p>
     * A duplicate key means the request conflicts with a row that already
     * exists, which is a statement about the request rather than a server
     * fault: unhandled it reached the catch-all as {@code 500}, telling the
     * caller to retry something that can never succeed. The constraint name and
     * the SQL stay out of the body — they describe the schema, not anything the
     * caller can act on, and naming them tells an unauthenticated caller which
     * values are already taken.
     * </p>
     *
     * @param  exception the violation raised by the persistence layer.
     * @return           a {@link ResponseEntity} carrying {@code 409} and an
     *                   RFC 9457 problem-detail body.
     */
    @ExceptionHandler(DuplicateKeyException.class)
    public ResponseEntity<Object> handleDuplicateKeyException(final DuplicateKeyException exception) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, SafeMessage.DUPLICATE_KEY);
        problem.setTitle(SafeMessage.DUPLICATE_KEY_TITLE);

        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    /**
     * Maps a write that lost an optimistic-locking race to {@code 409 Conflict}.
     *
     * <p>
     * The row was changed or removed between the moment the write read its version and the moment it ran. A caller
     * that named the version it read in {@code If-Match} is answered {@code 412} before it reaches here; this is the
     * answer for a write that named none, which can retry after reading the row again.
     * </p>
     *
     * @param  exception the failure raised by the persistence layer.
     * @return           a {@link ResponseEntity} carrying {@code 409} and an RFC 9457 problem-detail body.
     */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    public ResponseEntity<Object> handleOptimisticLockingFailure(final OptimisticLockingFailureException exception) {

        final ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT,
            "The resource was changed by another request; read it again and retry");
        problem.setTitle("Optimistic lock failure");

        return ResponseEntity.status(HttpStatus.CONFLICT).body(problem);
    }

    /**
     * Maps a write the store refused for a missing or disallowed value to
     * {@code 400 Bad Request}, and one repeating a unique value or breaking a
     * reference between records to {@code 409 Conflict}.
     *
     * <p>
     * The reactive peer of the servlet handler: a create endpoint validates the
     * fields a client must supply before the write, so this answers the writes
     * that reach the store without one. The request left the value out, so it
     * is a client error rather than a {@code 500} telling the caller to retry.
     * The SQLSTATE is read from R2DBC and JDBC failures alike; the column,
     * constraint and SQL stay out of the body, and the failure is logged, since
     * a missing value the server should have set is a server defect only the
     * log reveals. Any other integrity failure falls through to the generic
     * {@code 500}.
     * </p>
     *
     * @param  exception the violation raised by the persistence layer.
     * @return           a {@link ResponseEntity} carrying {@code 400} or
     *                   {@code 409} and an RFC 9457 problem-detail body, or the
     *                   generic {@code 500}.
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public
        ResponseEntity<Object> handleDataIntegrityViolationException(final DataIntegrityViolationException exception) {

        return handleUnexpectedException(exception);
    }

    private static
        ResponseEntity<Object> answerClassifiedFailure(final Exception exception, final ProblemDetail problem) {

        if (LOGGER.isWarnEnabled()) {

            LOGGER.warn("Answered a reactive request with {}: {}", problem.getStatus(), problem.getTitle(), exception);
        }
        return ResponseEntity.status(problem.getStatus()).body(problem);
    }

    /**
     * Maps an admitted call that outran its budget to {@code 504}.
     *
     * @param  exception the timeout raised when the call budget elapsed.
     * @return           a {@link ResponseEntity} carrying {@code 504} and an
     *                   RFC 9457 problem-detail body.
     */
    @ExceptionHandler(OperationTimedOutException.class)
    public ResponseEntity<Object> handleOperationTimedOutException(final OperationTimedOutException exception) {

        final ProblemDetail problem
            = ProblemDetail.forStatusAndDetail(HttpStatus.GATEWAY_TIMEOUT, "The operation exceeded its time budget");
        problem.setTitle("Operation timed out");

        return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT).body(problem);
    }

    @Nullable
    private static <T extends Throwable> T findCause(final Throwable exception, final Class<T> type) {

        Throwable cause = exception.getCause();

        while (cause != null) {

            if (type.isInstance(cause)) {

                return type.cast(cause);
            }
            cause = cause.getCause();
        }
        return null;
    }

    private static long retryAfterSeconds(final OperationOverloadedException exception) {

        return Math.max(1L, exception.getRetryAfter().toSeconds());
    }

    private static WebException adaptToWebException(final BaseException exception) {

        if (exception instanceof final WebException webException) {

            return webException;
        }
        return new WebAdapterException(exception);
    }
}
