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

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.groups.Default;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BeanValidation}, against a real Bean
 * Validation provider so the groups are resolved as they are at runtime.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BeanValidationTest {

    /** A valid subject. */
    private static final String SUBJECT = "Printer jammed";

    /** A valid priority. */
    private static final int PRIORITY = 2;

    /** The factory the validator is built from, closed after the class. */
    private static ValidatorFactory factory;

    /** The validator under test's collaborator. */
    private static Validator validator;

    @BeforeAll
    static void openValidator() {

        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeValidator() {

        factory.close();
    }

    @Test
    void shouldReturnTheSameBodyWhenEveryConstraintHolds() {

        final TicketBody body = new TicketBody(SUBJECT, PRIORITY, SUBJECT);

        final TicketBody validated = BeanValidation.validated(validator, body, Default.class, OnCreate.class);

        assertThat(validated).isSameAs(body);
    }

    @Test
    void shouldNameEveryOffendingFieldInOrderWhenTheBodyIsInvalid() {

        final TicketBody body = new TicketBody("", -1, SUBJECT);

        assertThatThrownBy(() -> BeanValidation.validated(validator, body, Default.class))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageStartingWith("Invalid input: priority: ")
            .hasMessageContaining("; subject: ");
    }

    @Test
    void shouldCheckTheCreateOnlyConstraintOnlyWhenItsGroupIsNamed() {

        final TicketBody body = new TicketBody(SUBJECT, PRIORITY, null);

        final TicketBody replaced = BeanValidation.validated(validator, body, Default.class);

        // The same body is a valid replacement and an invalid create, exactly as over REST.
        assertThat(replaced).isSameAs(body);
        assertThatThrownBy(() -> BeanValidation.validated(validator, body, Default.class, OnCreate.class))
            .isInstanceOf(InvalidInputException.class)
            .hasMessageContaining("reporter: ");
    }

    /** The group a create-only constraint belongs to. */
    private interface OnCreate {

        // Marker group
    }

    /**
     * A request body with constraints in the default and a create-only
     * group.
     *
     * @param subject  what the ticket is about.
     * @param priority how urgent it is.
     * @param reporter who reported it, required on create only.
     */
    private record TicketBody(
        @NotBlank String subject, @Positive int priority,
        @NotNull(groups = OnCreate.class) @Nullable String reporter) {}
}
