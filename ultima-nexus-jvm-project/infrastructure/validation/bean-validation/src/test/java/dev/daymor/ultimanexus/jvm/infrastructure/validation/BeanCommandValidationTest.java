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

import java.util.List;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.groups.Default;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandValidator;
import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;
import dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BeanCommandValidator} and the {@link BeanCommandValidation} it builds, against a real Bean
 * Validation provider so the groups are resolved as they are at runtime.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BeanCommandValidationTest {

    /** A valid title. */
    private static final String TITLE = "Quarterly report";

    /** The start of the violation reported for a blank title. */
    private static final String TITLE_VIOLATION = "title: ";

    /** The groups a create is validated against. */
    private static final List<Class<?>> CREATE_GROUPS = List.of(Default.class, RequiredOnCreate.class);

    /** The groups a replacement is validated against. */
    private static final List<Class<?>> REPLACE_GROUPS = List.of(Default.class);

    /** The factory the validator is built from, closed after the class. */
    private static ValidatorFactory factory;

    /** The validator the check runs. */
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
    void shouldRefuseCreateMissingFieldRequiredOnCreate() {

        final CommandWriteCheck<Report> validation
            = new BeanCommandValidator(validator).checking(CREATE_GROUPS, REPLACE_GROUPS);

        assertThatThrownBy(() -> validation.checkCreate(new Report(TITLE, null)))
            .isInstanceOf(InvalidInputException.class)
            .hasMessage("Invalid input: owner: must not be null");
    }

    @Test
    void shouldAcceptTheSameModelAsReplacement() {

        final CommandWriteCheck<Report> validation
            = new BeanCommandValidator(validator).checking(CREATE_GROUPS, REPLACE_GROUPS);

        assertThatCode(() -> validation.checkReplace(new Report(TITLE, null)))
            .as("a replacement may omit what only a create must carry")
            .doesNotThrowAnyException();
    }

    @Test
    void shouldRefuseDefaultGroupViolationOnEitherWrite() {

        final CommandWriteCheck<Report> validation
            = new BeanCommandValidator(validator).checking(CREATE_GROUPS, REPLACE_GROUPS);
        final Report blank = new Report("", "ops");

        assertThatThrownBy(() -> validation.checkCreate(blank)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(TITLE_VIOLATION);
        assertThatThrownBy(() -> validation.checkReplace(blank)).isInstanceOf(InvalidInputException.class)
            .hasMessageContaining(TITLE_VIOLATION);
    }

    @Test
    void shouldAcceptPartialModelAsPatchWhateverItsConstraintsSay() {

        final CommandWriteCheck<Report> validation
            = new BeanCommandValidator(validator).checking(CREATE_GROUPS, REPLACE_GROUPS);

        assertThatCode(() -> validation.checkPatch(new Report(null, null)))
            .as("a patch leaves out what it does not change, so no constraint of a whole model applies")
            .doesNotThrowAnyException();
    }

    @Test
    void shouldAcceptEveryModelWhenNoValidatorIsConfigured() {

        final CommandWriteCheck<Report> validation = CommandValidator.none().checking(CREATE_GROUPS, REPLACE_GROUPS);

        assertThatCode(() -> validation.checkCreate(new Report("", null))).doesNotThrowAnyException();
    }

    /**
     * A model with a default-group constraint and a create-only one.
     *
     * @param title what the report is called.
     * @param owner who owns it, required on create only.
     */
    private record Report(@NotBlank String title, @NotNull(groups = RequiredOnCreate.class) @Nullable String owner) {}
}
