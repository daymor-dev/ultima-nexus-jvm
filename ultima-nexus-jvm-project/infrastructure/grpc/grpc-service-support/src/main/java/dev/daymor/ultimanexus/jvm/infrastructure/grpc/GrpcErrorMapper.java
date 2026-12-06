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

package dev.daymor.ultimanexus.jvm.infrastructure.grpc;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

import io.grpc.Metadata;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;

import dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException;
import dev.daymor.ultimanexus.jvm.application.exception.BaseException;
import dev.daymor.ultimanexus.jvm.application.exception.BulkSafetyViolationException;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.application.exception.ErasureWithheldException;
import dev.daymor.ultimanexus.jvm.application.exception.ErrorKind;
import dev.daymor.ultimanexus.jvm.application.exception.IntegrityViolation;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidPatchOperationException;
import dev.daymor.ultimanexus.jvm.application.exception.MappedError;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionFailedException;
import dev.daymor.ultimanexus.jvm.application.exception.PreconditionNotSupportedException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldReadException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.exception.SafeMessage;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;
import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;
import dev.daymor.ultimanexus.jvm.application.exception.TransitionRejectedException;
import dev.daymor.ultimanexus.jvm.application.exception.UnsupportedPatchStrategyException;

/**
 * Classifies a framework exception into the gRPC status a client
 * receives.
 *
 * <p>
 * gRPC carries its own status vocabulary, so unlike a transport that
 * answers over HTTP there is no code to invent: the framework's failures
 * map onto the standard codes a generated client in any language already
 * understands. Mapping here — once, by exception type — is what keeps the
 * transports in agreement: the same failure on the same entity is
 * reported as "not found" whether the caller asked over REST, GraphQL, or
 * gRPC.
 * </p>
 *
 * <p>
 * An exception the framework does not recognise is deliberately reported
 * as {@link Status#INTERNAL} with a fixed generic description. Echoing an
 * arbitrary exception's message back to the caller is how stack details,
 * SQL fragments, and internal identifiers leak through a remote surface.
 * </p>
 *
 * {@snippet :
 *
 * responseObserver.onError(GrpcErrorMapper.toStatusException(exception));
 * }
 *
 * @author Malcolm Rozé
 * @see    Status
 * @since  0.9.0
 */
public final class GrpcErrorMapper {

    /** What an unrecognised failure reports, carrying no internal detail. */
    public static final String GENERIC_MESSAGE = "The request could not be completed";

    /** The trailing-metadata key carrying the framework's own error code. */
    public static final Metadata.Key<String> CODE_KEY
        = Metadata.Key.of("x-ultima-nexus-code", Metadata.ASCII_STRING_MARSHALLER);

    /** What a unary read that found no visible row reports. */
    private static final String NOT_FOUND_MESSAGE = "The requested record was not found";

    /**
     * The status of each recognised framework exception.
     *
     * <p>
     * A {@code LinkedHashMap} because the lookup walks it in order and
     * takes the first assignable entry: a more specific exception must
     * therefore be registered before any supertype it extends.
     * </p>
     */
    private static final Map<Class<? extends BaseException>, Status.Code> CODE_BY_EXCEPTION = buildCodeIndex();

    /** The status of each family of HTTP error status an {@code @ErrorMapping} can name. */
    private static final Map<ErrorKind, Status.Code> CODE_BY_KIND = buildKindIndex();

    private GrpcErrorMapper() {

        // Not instantiable
    }

    /**
     * Returns the failure of a unary read that found no row the caller may see.
     *
     * <p>
     * The wording is the same whatever hid the row (absent, owned by another subject, another tenant, soft-deleted), so
     * the answer never confirms that a hidden row exists.
     * </p>
     *
     * @return the {@code NOT_FOUND} failure.
     */
    public static StatusRuntimeException notFound() {

        return Status.NOT_FOUND.withDescription(NOT_FOUND_MESSAGE).asRuntimeException();
    }

    /**
     * Classifies the given throwable into the exception a procedure
     * reports to its caller.
     *
     * <p>
     * A recognised framework exception keeps its message, because those
     * messages are written for the caller, and carries the framework's
     * error code in the trailing metadata so a client can branch on it
     * without parsing prose. A write the store refused for a missing value
     * or a value a check constraint does not allow is
     * {@link Status#INVALID_ARGUMENT}, one repeating a unique value
     * {@link Status#ALREADY_EXISTS}, and one breaking a reference between
     * records {@link Status#FAILED_PRECONDITION} — the request broke the
     * constraint, not the server — described with the framework's safe wording and never the
     * column, constraint or SQL. A failed outbound HTTP call anywhere in the
     * cause chain is {@link Status#UNAVAILABLE}: the request was sound, a
     * service it depends on was not, so the caller may retry it; the
     * downstream answer is replaced by the framework's safe wording. Anything
     * else is replaced by {@link #GENERIC_MESSAGE}. A missing tenant anywhere
     * in the cause chain is {@link Status#INVALID_ARGUMENT}, since a
     * transaction manager opening a tenant-scoped JPA session reports it wrapped.
     * </p>
     *
     * <p>
     * An exception whose class carries {@code @ErrorMapping} is answered first, with the gRPC code nearest to its
     * HTTP status, the mapped wording, and the mapped code in the trailing metadata.
     * </p>
     *
     * @param  throwable the failure to classify.
     * @return           the status exception to report.
     */
    public static StatusRuntimeException toStatusException(final Throwable throwable) {

        final TenantRequiredException missingTenant = TenantRequiredException.foundIn(throwable).orElse(null);

        if (missingTenant != null) {

            return frameworkStatus(missingTenant);
        }
        return MappedError.of(throwable).map(GrpcErrorMapper::mappedStatus).orElseGet(() -> frameworkStatus(throwable));
    }

    private static StatusRuntimeException frameworkStatus(final Throwable throwable) {

        if (throwable instanceof final BaseException baseException) {

            final Metadata trailers = new Metadata();
            trailers.put(CODE_KEY, baseException.getCode());

            return statusOf(baseException).withDescription(baseException.getMessage()).asRuntimeException(trailers);
        }
        return IntegrityViolation.of(throwable)
            .map(GrpcErrorMapper::violationStatus)
            .orElseGet(() -> unclassifiedStatus(throwable))
            .asRuntimeException();
    }

    // The inverse of the HTTP mapping of the gRPC canonical codes (Google API design guide, "Errors"); a conflict or an
    // unprocessable request is FAILED_PRECONDITION, as it is for the framework's own exceptions.
    private static Map<ErrorKind, Status.Code> buildKindIndex() {

        final Map<ErrorKind, Status.Code> index = new EnumMap<>(ErrorKind.class);
        index.put(ErrorKind.UNAUTHENTICATED, Status.Code.UNAUTHENTICATED);
        index.put(ErrorKind.FORBIDDEN, Status.Code.PERMISSION_DENIED);
        index.put(ErrorKind.NOT_FOUND, Status.Code.NOT_FOUND);
        index.put(ErrorKind.CONFLICT, Status.Code.FAILED_PRECONDITION);
        index.put(ErrorKind.RATE_LIMITED, Status.Code.RESOURCE_EXHAUSTED);
        index.put(ErrorKind.TIMEOUT, Status.Code.DEADLINE_EXCEEDED);
        index.put(ErrorKind.NOT_IMPLEMENTED, Status.Code.UNIMPLEMENTED);
        index.put(ErrorKind.UNAVAILABLE, Status.Code.UNAVAILABLE);
        index.put(ErrorKind.INVALID, Status.Code.INVALID_ARGUMENT);
        index.put(ErrorKind.INTERNAL, Status.Code.INTERNAL);

        if (index.size() != ErrorKind.values().length) {

            throw new IllegalStateException("every ErrorKind needs an entry in the table");
        }
        return Collections.unmodifiableMap(index);
    }

    private static StatusRuntimeException mappedStatus(final MappedError mapped) {

        final Metadata trailers = new Metadata();
        trailers.put(CODE_KEY, mapped.code());

        return Status.fromCode(CODE_BY_KIND.get(mapped.kind()))
            .withDescription(mapped.message())
            .asRuntimeException(trailers);
    }

    private static Status unclassifiedStatus(final Throwable throwable) {

        if (HttpClientException.isCauseOf(throwable)) {

            return Status.UNAVAILABLE.withDescription(SafeMessage.UPSTREAM_FAILURE);
        }
        return Status.INTERNAL.withDescription(GENERIC_MESSAGE);
    }

    private static Status violationStatus(final IntegrityViolation violation) {

        return switch (violation) {

            case MISSING_VALUE -> Status.INVALID_ARGUMENT.withDescription(SafeMessage.MISSING_VALUE);
            // FAILED_PRECONDITION rather than ALREADY_EXISTS: the related rows must change before a retry can pass,
            // like deleting a directory that is not empty.
            case BROKEN_REFERENCE -> Status.FAILED_PRECONDITION.withDescription(SafeMessage.BROKEN_REFERENCE);
            case DUPLICATE_VALUE -> Status.ALREADY_EXISTS.withDescription(SafeMessage.DUPLICATE_KEY);
            case DISALLOWED_VALUE -> Status.INVALID_ARGUMENT.withDescription(SafeMessage.DISALLOWED_VALUE);
        };
    }

    /**
     * Returns the gRPC status a recognised framework exception maps to.
     *
     * @param  exception the framework exception.
     * @return           the mapped status.
     */
    public static Status statusOf(final BaseException exception) {

        for (final Map.Entry<Class<? extends BaseException>, Status.Code> entry: CODE_BY_EXCEPTION.entrySet()) {

            if (entry.getKey().isInstance(exception)) {

                return Status.fromCode(entry.getValue());
            }
        }
        return Status.INTERNAL;
    }

    private static Map<Class<? extends BaseException>, Status.Code> buildCodeIndex() {

        final Map<Class<? extends BaseException>, Status.Code> index = new LinkedHashMap<>();
        index.put(NotFoundException.class, Status.Code.NOT_FOUND);
        index.put(RestrictedFieldReadException.class, Status.Code.PERMISSION_DENIED);
        index.put(RestrictedFieldWriteException.class, Status.Code.PERMISSION_DENIED);
        index.put(ErasureWithheldException.class, Status.Code.PERMISSION_DENIED);
        index.put(RowOwnershipViolationException.class, Status.Code.PERMISSION_DENIED);
        index.put(SubjectAccessDeniedException.class, Status.Code.PERMISSION_DENIED);
        index.put(SubjectAuthenticationRequiredException.class, Status.Code.UNAUTHENTICATED);
        // A precondition failure and a rejected transition are both "the state moved under you", which is
        // exactly what FAILED_PRECONDITION means; ABORTED is reserved for a retryable concurrency conflict.
        index.put(PreconditionFailedException.class, Status.Code.FAILED_PRECONDITION);
        index.put(TransitionRejectedException.class, Status.Code.FAILED_PRECONDITION);
        // The store cannot read the row back to test the caller's precondition: the call is not implemented for it.
        index.put(PreconditionNotSupportedException.class, Status.Code.UNIMPLEMENTED);
        index.put(DomainInvariantException.class, Status.Code.FAILED_PRECONDITION);
        index.put(InvalidInputException.class, Status.Code.INVALID_ARGUMENT);
        index.put(TenantRequiredException.class, Status.Code.INVALID_ARGUMENT);
        index.put(InvalidPatchOperationException.class, Status.Code.INVALID_ARGUMENT);
        index.put(UnsupportedPatchStrategyException.class, Status.Code.INVALID_ARGUMENT);
        index.put(BulkSafetyViolationException.class, Status.Code.INVALID_ARGUMENT);
        return Collections.unmodifiableMap(index);
    }
}
