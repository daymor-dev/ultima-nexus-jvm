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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.validation.BindException;

import dev.daymor.ultimanexus.jvm.application.contract.graphql.GraphQlError;
import dev.daymor.ultimanexus.jvm.application.contract.graphql.GraphQlErrorType;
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
 * Classifies a framework exception into a neutral {@link GraphQlError}.
 *
 * <p>
 * GraphQL always answers {@code 200 OK}, so the classification a REST
 * surface would express as a status code has to travel inside the error
 * instead. Mapping here — once, by exception type — is what keeps the two
 * transports in agreement: the same failure on the same entity is
 * reported as {@code NOT_FOUND} whether the caller asked over REST or
 * over GraphQL.
 * </p>
 *
 * <p>
 * An exception the framework does not recognise is deliberately reported
 * as {@link GraphQlErrorType#INTERNAL_ERROR} with a fixed generic
 * message. Echoing an arbitrary exception's message back to the caller
 * is how stack details, SQL fragments, and internal identifiers leak
 * through a GraphQL surface.
 * </p>
 *
 * {@snippet :
 *
 * GraphQlError error = GraphQlErrorMapper.toError(exception);
 * }
 *
 * @author Malcolm Rozé
 * @see    GraphQlError
 * @since  0.9.0
 */
public final class GraphQlErrorMapper {

    /** What an unrecognised failure reports, carrying no internal detail. */
    public static final String GENERIC_MESSAGE = "The request could not be completed";

    /** The extension key carrying the framework's own error code. */
    public static final String CODE_EXTENSION = "code";

    /**
     * The classification of each recognised framework exception.
     *
     * <p>
     * A {@code LinkedHashMap} because the lookup walks it in order and
     * takes the first assignable entry: a more specific exception must
     * therefore be registered before any supertype it extends.
     * </p>
     */
    private static final Map<Class<? extends BaseException>, GraphQlErrorType> TYPE_BY_EXCEPTION = buildTypeIndex();

    /** The error type of each family of HTTP error status an {@code @ErrorMapping} can name. */
    private static final Map<ErrorKind, GraphQlErrorType> TYPE_BY_KIND = buildKindIndex();

    private GraphQlErrorMapper() {

        // Not instantiable
    }

    /**
     * Classifies the given throwable.
     *
     * <p>
     * A recognised framework exception keeps its message, because those
     * messages are written for the caller. A write the store refused for a
     * missing value or a value a check constraint does not allow is a bad
     * request, and one repeating a unique value or breaking a reference
     * between records a conflict, each described with the framework's safe wording. A failed
     * outbound HTTP call anywhere in the cause chain is
     * {@link GraphQlErrorType#UNAVAILABLE}, likewise in safe wording. Anything
     * else is replaced by {@link #GENERIC_MESSAGE}. A missing tenant anywhere
     * in the cause chain is {@link GraphQlErrorType#BAD_REQUEST}, since a
     * transaction manager opening a tenant-scoped JPA session reports it wrapped.
     * </p>
     *
     * <p>
     * An exception whose class carries {@code @ErrorMapping} is answered first, with the error type nearest to its
     * HTTP status, the mapped wording, and the mapped code as the {@code code} extension.
     * </p>
     *
     * @param  throwable the failure to classify.
     * @return           the neutral error to report.
     */
    public static GraphQlError toError(final Throwable throwable) {

        final TenantRequiredException missingTenant = TenantRequiredException.foundIn(throwable).orElse(null);

        if (missingTenant != null) {

            return frameworkError(missingTenant);
        }
        return MappedError.of(throwable)
            .map(GraphQlErrorMapper::mappedError)
            .orElseGet(() -> frameworkError(throwable));
    }

    private static GraphQlError frameworkError(final Throwable throwable) {

        if (throwable instanceof final BaseException baseException) {

            return GraphQlError.of(typeOf(baseException), baseException.getMessage())
                .withExtension(CODE_EXTENSION, baseException.getCode());
        }

        // An argument the engine could not convert into its declared type — a malformed identifier, an unknown
        // enum constant, an unparsable date — is the caller's mistake. Its message echoes the rejected value and
        // the target type, so only the safe wording leaves.
        if (throwable instanceof BindException) {

            return GraphQlError.of(GraphQlErrorType.BAD_REQUEST, SafeMessage.BAD_REQUEST)
                .withExtension(CODE_EXTENSION, SafeMessage.BAD_REQUEST_CODE);
        }
        return IntegrityViolation.of(throwable)
            .map(GraphQlErrorMapper::violationError)
            .orElseGet(() -> unclassifiedError(throwable));
    }

    private static Map<ErrorKind, GraphQlErrorType> buildKindIndex() {

        final Map<ErrorKind, GraphQlErrorType> index = new EnumMap<>(ErrorKind.class);
        index.put(ErrorKind.UNAUTHENTICATED, GraphQlErrorType.UNAUTHORIZED);
        index.put(ErrorKind.FORBIDDEN, GraphQlErrorType.FORBIDDEN);
        index.put(ErrorKind.NOT_FOUND, GraphQlErrorType.NOT_FOUND);
        index.put(ErrorKind.CONFLICT, GraphQlErrorType.CONFLICT);
        index.put(ErrorKind.RATE_LIMITED, GraphQlErrorType.UNAVAILABLE);
        index.put(ErrorKind.TIMEOUT, GraphQlErrorType.UNAVAILABLE);
        index.put(ErrorKind.UNAVAILABLE, GraphQlErrorType.UNAVAILABLE);
        index.put(ErrorKind.INVALID, GraphQlErrorType.BAD_REQUEST);
        index.put(ErrorKind.NOT_IMPLEMENTED, GraphQlErrorType.INTERNAL_ERROR);
        index.put(ErrorKind.INTERNAL, GraphQlErrorType.INTERNAL_ERROR);

        if (index.size() != ErrorKind.values().length) {

            throw new IllegalStateException("every ErrorKind needs an entry in the table");
        }
        return Collections.unmodifiableMap(index);
    }

    private static GraphQlError mappedError(final MappedError mapped) {

        return GraphQlError.of(TYPE_BY_KIND.get(mapped.kind()), mapped.message())
            .withExtension(CODE_EXTENSION, mapped.code());
    }

    private static GraphQlError unclassifiedError(final Throwable throwable) {

        if (HttpClientException.isCauseOf(throwable)) {

            return GraphQlError.of(GraphQlErrorType.UNAVAILABLE, SafeMessage.UPSTREAM_FAILURE);
        }
        return GraphQlError.of(GraphQlErrorType.INTERNAL_ERROR, GENERIC_MESSAGE);
    }

    // A write the store refused names the constraint, the column and the SQL in its message, so only the
    // framework's safe wording leaves -- the classification is what the caller can act on.
    private static GraphQlError violationError(final IntegrityViolation violation) {

        return switch (violation) {

            case MISSING_VALUE -> GraphQlError.of(GraphQlErrorType.BAD_REQUEST, SafeMessage.MISSING_VALUE);
            case BROKEN_REFERENCE -> GraphQlError.of(GraphQlErrorType.CONFLICT, SafeMessage.BROKEN_REFERENCE);
            case DUPLICATE_VALUE -> GraphQlError.of(GraphQlErrorType.CONFLICT, SafeMessage.DUPLICATE_KEY);
            case DISALLOWED_VALUE -> GraphQlError.of(GraphQlErrorType.BAD_REQUEST, SafeMessage.DISALLOWED_VALUE);
        };
    }

    private static GraphQlErrorType typeOf(final BaseException exception) {

        for (final Map.Entry<Class<? extends BaseException>, GraphQlErrorType> entry: TYPE_BY_EXCEPTION.entrySet()) {

            if (entry.getKey().isInstance(exception)) {

                return entry.getValue();
            }
        }
        return GraphQlErrorType.INTERNAL_ERROR;
    }

    private static Map<Class<? extends BaseException>, GraphQlErrorType> buildTypeIndex() {

        final Map<Class<? extends BaseException>, GraphQlErrorType> index = new LinkedHashMap<>();
        index.put(NotFoundException.class, GraphQlErrorType.NOT_FOUND);
        index.put(RestrictedFieldReadException.class, GraphQlErrorType.FORBIDDEN);
        index.put(RestrictedFieldWriteException.class, GraphQlErrorType.FORBIDDEN);
        index.put(RowOwnershipViolationException.class, GraphQlErrorType.FORBIDDEN);
        index.put(ErasureWithheldException.class, GraphQlErrorType.FORBIDDEN);
        index.put(SubjectAccessDeniedException.class, GraphQlErrorType.FORBIDDEN);
        index.put(SubjectAuthenticationRequiredException.class, GraphQlErrorType.UNAUTHORIZED);
        index.put(PreconditionFailedException.class, GraphQlErrorType.CONFLICT);
        index.put(TransitionRejectedException.class, GraphQlErrorType.CONFLICT);
        index.put(DomainInvariantException.class, GraphQlErrorType.CONFLICT);
        index.put(InvalidInputException.class, GraphQlErrorType.BAD_REQUEST);
        index.put(TenantRequiredException.class, GraphQlErrorType.BAD_REQUEST);
        index.put(InvalidPatchOperationException.class, GraphQlErrorType.BAD_REQUEST);
        index.put(UnsupportedPatchStrategyException.class, GraphQlErrorType.BAD_REQUEST);
        index.put(BulkSafetyViolationException.class, GraphQlErrorType.BAD_REQUEST);
        return Collections.unmodifiableMap(index);
    }
}
