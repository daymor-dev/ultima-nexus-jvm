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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.exception;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.springframework.context.MessageSourceResolvable;
import org.springframework.core.MethodParameter;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.validation.ObjectError;
import org.springframework.validation.method.MethodValidationResult;
import org.springframework.validation.method.ParameterValidationResult;

import dev.daymor.ultimanexus.jvm.annotation.ProblemType;

/**
 * Builds an RFC 9457 {@link ProblemDetail} body for bean-validation
 * rejections.
 *
 * <p>
 * The returned body carries Spring's standard
 * {@code status}/{@code title}/{@code detail} members plus a
 * non-standard {@code errors} extension — an array of per-field
 * objects each with a {@code field} and {@code message}. The
 * extension key is a stable, well-known shape adopters can match
 * against without parsing free-text {@code detail} strings.
 * </p>
 *
 * <p>
 * When the framework's
 * {@link ErrorResponseProperties#baseUri() base URI} is configured
 * and the request body class carries a {@link ProblemType}
 * annotation, the factory also sets the {@code type} member.
 * Otherwise it omits {@code type}, which RFC 9457 treats as
 * {@code about:blank}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ValidationProblemDetailFactory {

    /**
     * The standard extension key — an array of per-field validation
     * failures.
     */
    public static final String ERRORS_PROPERTY = "errors";

    /** The member of an {@code errors} entry naming the rejected field or object. */
    public static final String FIELD_KEY = "field";

    /** The member of an {@code errors} entry carrying the human-readable message. */
    public static final String MESSAGE_KEY = "message";

    /** The member of an {@code errors} entry carrying the constraint code, when one is known. */
    public static final String CODE_KEY = "code";

    /** The {@code detail} text emitted for request-body rejections. */
    private static final String VALIDATION_FAILED_DETAIL = "Validation failed for the request body";

    /** The {@code detail} text emitted for parameter-level rejections. */
    private static final String CONSTRAINT_VIOLATION_DETAIL = "Constraint violation on request arguments";

    /** Fallback message when the underlying source has none. */
    private static final String INVALID_VALUE_FALLBACK = "Invalid value";

    /** The {@code type} URI resolver shared with the handler. */
    private final ProblemTypeResolver typeResolver;

    /**
     * Creates a factory backed by the given type-URI resolver.
     *
     * @param typeResolver the resolver responsible for the
     *                     {@code type} URI; must not be
     *                     {@code null}.
     */
    public ValidationProblemDetailFactory(final ProblemTypeResolver typeResolver) {

        this.typeResolver = Objects.requireNonNull(typeResolver, "typeResolver");
    }

    /**
     * Returns the underlying {@link ProblemTypeResolver} so peer
     * handlers can share the same resolver instance without
     * a second constructor parameter on the
     * {@code ControllerExceptionHandler}.
     *
     * @return the resolver, never {@code null}.
     */
    public ProblemTypeResolver getTypeResolver() {

        return typeResolver;
    }

    /**
     * Builds a {@code 400 Bad Request} problem detail from the
     * {@link BindingResult} of a failed request-body validation
     * ({@code @Valid} or {@code @Validated}). Adds an {@code errors} array entry for every
     * {@link FieldError} and every global {@link ObjectError}.
     *
     * <p>
     * Taking the {@link BindingResult} rather than the exception is
     * what makes this usable from both stacks: the servlet
     * {@code MethodArgumentNotValidException} and the reactive
     * {@code WebExchangeBindException} are unrelated types that both
     * implement {@link BindingResult}, so the body a caller reads is
     * identical on either transport.
     * </p>
     *
     * @param  bindingResult the binding result carrying the
     *                       rejections; must not be {@code null}.
     * @return               the populated problem detail.
     */
    public ProblemDetail forBodyValidation(final BindingResult bindingResult) {

        final ProblemDetail problem
            = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, VALIDATION_FAILED_DETAIL);
        problem.setTitle("Validation Failed");
        problem.setProperty(ERRORS_PROPERTY, toFieldErrorList(bindingResult));

        final Object target = bindingResult.getTarget();
        final Class<?> carrier;

        if (target == null) {

            carrier = null;
        } else {

            carrier = target.getClass();
        }
        final URI typeUri = typeResolver.resolve(carrier);

        if (typeUri != null) {

            problem.setType(typeUri);
        }
        return problem;
    }

    /**
     * Builds a {@code 400 Bad Request} problem detail from the
     * result of Spring's method-level validation on path/query/header
     * parameters. Each {@link MessageSourceResolvable} carried by
     * every {@link ParameterValidationResult} becomes one
     * {@code errors} entry, keyed by the parameter name.
     *
     * <p>
     * {@link MethodValidationResult} is the transport-neutral
     * super-interface of the servlet
     * {@code HandlerMethodValidationException} and its reactive peer,
     * so one body shape serves both stacks.
     * </p>
     *
     * @param  result the method-validation result carrying the
     *                rejections; must not be {@code null}.
     * @return        the populated problem detail.
     */
    public ProblemDetail forParameterValidation(final MethodValidationResult result) {

        final ProblemDetail problem
            = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, CONSTRAINT_VIOLATION_DETAIL);
        problem.setTitle("Constraint Violation");
        problem.setProperty(ERRORS_PROPERTY, toParameterErrorList(result));
        return problem;
    }

    private static List<Map<String, Object>> toFieldErrorList(final BindingResult bindingResult) {

        final List<Map<String, Object>> entries = new ArrayList<>();

        for (final FieldError fieldError: bindingResult.getFieldErrors()) {

            entries.add(errorEntry(fieldError.getField(), defaultMessage(fieldError.getDefaultMessage()),
                fieldError.getCode()));
        }

        for (final ObjectError globalError: bindingResult.getGlobalErrors()) {

            entries.add(errorEntry(globalError.getObjectName(), defaultMessage(globalError.getDefaultMessage()),
                globalError.getCode()));
        }
        return Collections.unmodifiableList(entries);
    }

    private static List<Map<String, Object>> toParameterErrorList(final MethodValidationResult result) {

        final List<Map<String, Object>> entries = new ArrayList<>();

        for (final ParameterValidationResult parameter: result.getParameterValidationResults()) {

            final String name = parameterName(parameter.getMethodParameter());

            for (final MessageSourceResolvable resolvable: parameter.getResolvableErrors()) {

                entries.add(errorEntry(name, defaultMessage(resolvable.getDefaultMessage()), null));
            }
        }
        return Collections.unmodifiableList(entries);
    }

    private static String parameterName(final MethodParameter parameter) {

        final String name = parameter.getParameterName();

        if (name == null) {

            return "arg" + parameter.getParameterIndex();
        }
        return name;
    }

    // A plain ordered map, not a record: the problem detail's extension members are written by
    // whichever JSON codec the application runs, and a codec that does not know a type writes it as
    // its toString() -- DSL-JSON did, so every entry reached the client as a string with no field.
    private static
        Map<String, Object> errorEntry(final String field, final String message, @Nullable final String code) {

        final Map<String, Object> entry = new LinkedHashMap<>();
        entry.put(FIELD_KEY, field);
        entry.put(MESSAGE_KEY, message);

        if (code != null) {

            entry.put(CODE_KEY, code);
        }
        return Collections.unmodifiableMap(entry);
    }

    private static String defaultMessage(@Nullable final String raw) {

        if (raw == null) {

            return INVALID_VALUE_FALLBACK;
        }
        return raw;
    }
}
