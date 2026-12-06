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

package dev.daymor.ultimanexus.jvm.infrastructure.validation;

import java.util.Collection;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * Validates an inbound value against the same Jakarta Bean Validation groups
 * the REST surface validates its request body against.
 *
 * <p>
 * Every transport that is not a REST controller — a gRPC procedure, a message
 * consumer, a command-line command — receives its payload outside Spring's
 * {@code @Validated} binding, so it validates here instead, with the groups
 * the generated code names: a create against the entity's groups of every
 * write, the framework's {@code RequiredOnCreate} group, then its create-only
 * groups; a replacement against the groups of every write and its
 * replace-only groups.
 * </p>
 *
 * <p>
 * A violation is reported as {@link InvalidInputException} — the exception
 * every transport already maps to its "invalid argument" answer, {@code 400}
 * over REST, {@code INVALID_ARGUMENT} over gRPC — naming each offending field
 * with its message, sorted so the description is stable from one call to the
 * next.
 * </p>
 *
 * {@snippet :
 *
 * OrderRequest body
 *     = BeanValidation.validated(validator, toRequestBody(payload), Default.class, RequiredOnCreate.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    BeanCommandValidation
 * @since  0.9.0
 */
public final class BeanValidation {

    /** Opens the description of a rejected value. */
    private static final String INVALID_PREFIX = "Invalid input: ";

    private BeanValidation() {

        // Not instantiable
    }

    /**
     * Returns the value once it satisfies every constraint of the given
     * groups.
     *
     * {@snippet :
     *
     * OrderModel order = BeanValidation.validated(validator, model, Default.class);
     * }
     *
     * @param  <T>                   the value type.
     * @param  validator             the application's validator.
     * @param  value                 the value to check.
     * @param  groups                the validation groups, in order.
     * @return                       the value, unchanged.
     * @throws InvalidInputException when the value violates a constraint,
     *                               naming each offending field.
     */
    public static <T> T validated(final Validator validator, final T value, final Class<?>... groups) {

        Objects.requireNonNull(validator, "validator");
        Objects.requireNonNull(value, "value");
        final Set<ConstraintViolation<T>> violations = validator.validate(value, groups);

        if (violations.isEmpty()) {

            return value;
        }
        throw new InvalidInputException(describe(violations));
    }

    /**
     * Describes the violations as {@code field: message} pairs.
     *
     * @param  violations the violations, never empty.
     * @return            the description.
     */
    static String describe(final Collection<? extends ConstraintViolation<?>> violations) {

        return INVALID_PREFIX
            + violations.stream()
                .map(violation -> violation.getPropertyPath() + ": " + violation.getMessage())
                .sorted()
                .collect(Collectors.joining("; "));
    }
}
