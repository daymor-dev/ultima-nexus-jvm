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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk;

import java.util.ArrayList;
import java.util.List;

import jakarta.validation.groups.Default;

import org.junit.jupiter.api.Test;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.validation.Errors;
import org.springframework.validation.FieldError;
import org.springframework.validation.SmartValidator;

import dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkRequest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link BulkItemsValidator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkItemsValidatorTest {

    /** The binding-result object name. */
    private static final String OBJECT_NAME = "bulkRequest";

    /** The rejected item field. */
    private static final String NAME = "name";

    /** The rejection message. */
    private static final String BLANK = "must not be blank";

    /** A valid item. */
    private static final Widget VALID = new Widget("sprocket");

    /** An item whose name is blank. */
    private static final Widget INVALID = new Widget("");

    @Test
    void shouldNameItemIndexWhenItemIsInvalid() {

        final BulkRequest<Widget> request = BulkRequest.of(List.of(VALID, VALID, INVALID));
        final BindingResult errors = new BeanPropertyBindingResult(request, OBJECT_NAME);

        new BulkItemsValidator(new RecordingValidator(), List.of()).validate(request, errors, Default.class);

        assertThat(errors.getFieldErrors()).singleElement()
            .satisfies(error -> assertThat(error.getField()).isEqualTo("items[2].name"))
            .satisfies(error -> assertThat(error.getDefaultMessage()).isEqualTo(BLANK));
        assertThat(errors.getNestedPath()).isEmpty();
    }

    @Test
    void shouldValidateEveryItemWhenAllAreValid() {

        final BulkRequest<Widget> request = BulkRequest.of(List.of(VALID, VALID));
        final BindingResult errors = new BeanPropertyBindingResult(request, OBJECT_NAME);
        final RecordingValidator itemValidator = new RecordingValidator();

        new BulkItemsValidator(itemValidator, List.of()).validate(request, errors);

        assertThat(errors.hasErrors()).isFalse();
        assertThat(itemValidator.calls).hasSize(2).allSatisfy(groups -> assertThat(groups).isEmpty());
    }

    @Test
    void shouldPassHintsThroughWhenControllerDeclaresNoGroups() {

        final RecordingValidator itemValidator = new RecordingValidator();

        validateOne(new BulkItemsValidator(itemValidator, List.of()), Default.class, OnCreate.class);

        assertThat(itemValidator.calls).containsExactly(List.of(Default.class, OnCreate.class));
    }

    @Test
    void shouldReplaceDefaultGroupWhenControllerDeclaresGroups() {

        final RecordingValidator itemValidator = new RecordingValidator();

        validateOne(new BulkItemsValidator(itemValidator, List.of(Strict.class)), Default.class, OnCreate.class);

        assertThat(itemValidator.calls).containsExactly(List.of(Strict.class, OnCreate.class));
    }

    @Test
    void shouldUseDeclaredGroupsWhenParameterCarriesNoHints() {

        final RecordingValidator itemValidator = new RecordingValidator();

        validateOne(new BulkItemsValidator(itemValidator, List.of(Strict.class)));

        assertThat(itemValidator.calls).containsExactly(List.of(Strict.class));
    }

    @Test
    void shouldSupportOnlyBulkEnvelope() {

        final BulkItemsValidator validator = new BulkItemsValidator(new RecordingValidator(), List.of());

        assertThat(validator.supports(BulkRequest.class)).isTrue();
        assertThat(validator.supports(Widget.class)).isFalse();
    }

    private static void validateOne(final BulkItemsValidator validator, final Object... hints) {

        final BulkRequest<Widget> request = BulkRequest.of(List.of(VALID));
        validator.validate(request, new BeanPropertyBindingResult(request, OBJECT_NAME), hints);
    }

    /**
     * A bulk item.
     *
     * @param name the item name.
     */
    record Widget(String name) {}

    /** A validation group standing in for the create group. */
    interface OnCreate {}

    /** A validation group a controller declares. */
    interface Strict {}

    /**
     * Records the groups of every call and rejects a blank name the way
     * Spring's Bean Validation adapter does — as a field error under the
     * current nested path.
     */
    private static final class RecordingValidator implements SmartValidator {

        /** The groups of each call, in call order. */
        private final List<List<Object>> calls = new ArrayList<>();

        @Override
        public boolean supports(final Class<?> clazz) {

            return Widget.class.equals(clazz);
        }

        @Override
        public void validate(final Object target, final Errors errors) {

            validate(target, errors, new Object[0]);
        }

        @Override
        public void validate(final Object target, final Errors errors, final Object... validationHints) {

            calls.add(List.of(validationHints));

            if (target instanceof final Widget widget
                && widget.name().isBlank()
                && errors instanceof final BindingResult bindingResult) {

                bindingResult.addError(new FieldError(errors.getObjectName(), errors.getNestedPath() + NAME, BLANK));
            }
        }
    }
}
